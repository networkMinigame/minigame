package networkgame.client;

import com.formdev.flatlaf.FlatLightLaf;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import networkgame.client.assets.CatAssets;
import networkgame.client.assets.ClientAssets;
import networkgame.client.assets.QuitDialogAssets;
import networkgame.client.assets.ResourceImages;
import networkgame.client.audio.SoundPlayer;
import networkgame.client.controller.ClientFrontController;
import networkgame.client.controller.ReconnectController;
import networkgame.client.controller.ScreenController;
import networkgame.client.controller.ScreenRouter;
import networkgame.client.controller.ScreenType;
import networkgame.client.network.Client;
import networkgame.client.screen.dodge.controller.DodgeController;
import networkgame.client.screen.dodge.view.assets.DodgeAssetLoader;
import networkgame.client.screen.loading.controller.LoadingController;
import networkgame.client.screen.lobby.controller.LobbyController;
import networkgame.client.screen.lobby.view.assets.LobbyAssetLoader;
import networkgame.client.screen.result.controller.ResultController;
import networkgame.client.screen.train.controller.TrainController;
import networkgame.client.screen.train.view.assets.TrainAssets;
import networkgame.lobby.LobbyWalkArea;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.MiniGameType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 클라이언트 실행 진입점. 로비·경기 에셋을 읽고 서버에 연결한 뒤 로비 창을 띄운다.
 */
public class ClientMain {
    private static final Logger log = LoggerFactory.getLogger(ClientMain.class);
    private static final String HOST = "localhost";
    private static final int PORT = 12345;
    private static final int JOIN_CHARACTER_PLACEHOLDER = 0;
    private static final String LOADING_BACKGROUND = "map/loading-noticeboard.png";

    private final SoundPlayer sounds;
    private JFrame activeWindow;

    ClientMain(SoundPlayer sounds) {
        this.sounds = sounds;
    }

    public static void main(String[] args) {
        AtomicReference<String> enteredName = new AtomicReference<>();
        try {
            SwingUtilities.invokeAndWait(() -> {
                FlatLightLaf.setup();
                enteredName.set(NamePrompt.show());
            });
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            log.warn("이름 입력 중단", error);
            return;
        } catch (InvocationTargetException error) {
            log.error("이름 입력 실패", error.getCause());
            return;
        }
        String playerName = enteredName.get();
        if (playerName == null) {
            return;
        }
        ClientAssets assets;
        SoundPlayer sounds;
        try {
            assets = new ClientAssets(
                    CatAssets.load(),
                    LobbyAssetLoader.load(),
                    DodgeAssetLoader.load(),
                    TrainAssets.load(),
                    QuitDialogAssets.load(),
                    ResourceImages.read(LOADING_BACKGROUND));
            sounds = SoundPlayer.load();
            log.info("클라이언트 에셋 준비 완료");
        } catch (IOException e) {
            log.error("클라이언트 에셋 로딩 실패", e);
            showErrorDialog("에셋 오류", e.getMessage());
            return;
        }

        LobbyWalkArea walkArea = LobbyWalkArea.standard();
        Client client;
        try {
            client = new Client(HOST, PORT);
        } catch (IOException e) {
            SwingUtilities.invokeLater(sounds::close);
            log.warn("서버 연결 실패 {}:{}", HOST, PORT, e);
            showErrorDialog("서버 연결", "연결 실패");
            return;
        }

        SwingUtilities.invokeLater(() -> {
            new ClientMain(sounds)
                    .startClient(client, assets, walkArea, new ClientMsg.Join(playerName, JOIN_CHARACTER_PLACEHOLDER));
        });
    }

    private boolean startClient(Client client, ClientAssets assets, LobbyWalkArea walkArea, ClientMsg.Join join) {
        boolean started = startWindow(client, window -> startFrontController(window, client, assets, walkArea, join));
        if (isInitialStartupFailure(started)) {
            JOptionPane.showMessageDialog(null, "화면을 시작하지 못했습니다.", "화면 오류", JOptionPane.ERROR_MESSAGE);
        }
        return started;
    }

    private boolean isInitialStartupFailure(boolean started) {
        return !started && activeWindow == null;
    }

    boolean startWindow(Client client, Consumer<JFrame> start) {
        JFrame window = null;
        boolean started = false;
        try {
            window = new JFrame();
            start.accept(window);
            // 새 창이 정상적으로 시작된 뒤에만 이전 창에서 음원 관리를 넘겨받는다.
            installAudio(window);
            started = true;
            return true;
        } catch (RuntimeException error) {
            log.error("클라이언트 화면 시작 실패 reconnect={}", activeWindow != null, error);
            return false;
        } finally {
            if (!started) {
                if (window != null) window.dispose();
                client.close();
                if (activeWindow == null) sounds.close();
            }
        }
    }

    private void startFrontController(
            JFrame window, Client client, ClientAssets assets, LobbyWalkArea walkArea, ClientMsg.Join join) {
        ReconnectController reconnect =
                new ReconnectController(window, client, connected -> startClient(connected, assets, walkArea, join));
        ScreenRouter screenRouter = createScreenRouter(assets, walkArea, client::send);
        new ClientFrontController(window, client, join, screenRouter, assets.quitDialog(), () -> {
                    sounds.stopAll();
                    reconnect.showReconnectOptions("서버 연결이 끊겼습니다.");
                })
                .start();
    }

    private ScreenRouter createScreenRouter(ClientAssets assets, LobbyWalkArea walkArea, Consumer<ClientMsg> send) {
        LobbyController lobby = new LobbyController(assets.lobby(), assets.cats(), walkArea, send, sounds::play);
        Map<ScreenType, Supplier<ScreenController>> screenFactories = Map.of(
                ScreenType.LOBBY, () -> lobby,
                ScreenType.LOADING, () -> new LoadingController(assets.loadingBackground(), System.nanoTime()));
        EnumMap<MiniGameType, Supplier<ScreenController>> gameScreenFactories = new EnumMap<>(MiniGameType.class);
        // 화면 등록은 WELCOME보다 이르므로 두 게임 모두 LOAD_GAME 때 내 ID를 읽는다.
        gameScreenFactories.put(
                MiniGameType.DODGE,
                () -> new DodgeController(
                        assets.dodge(), assets.cats()::idleSprite, send, lobby.localPlayerId(), sounds::play));
        gameScreenFactories.put(
                MiniGameType.TRAIN,
                () -> new TrainController(
                        assets.train(), assets.cats()::sprite, lobby.localPlayerId(), send, sounds::play));
        return new ScreenRouter(
                screenFactories,
                gameScreenFactories,
                send,
                result -> new ResultController(result, assets.cats()::frontFacingSprite),
                sounds);
    }

    void installAudio(JFrame window) {
        activeWindow = window;
        window.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent event) {
                // 재접속에 성공하면 새 창을 연 다음 이전 창이 닫힌다.
                if (window.equals(activeWindow)) sounds.close();
            }
        });
    }

    // 대화상자도 Swing 화면이라 EDT에서 띄운다.
    private static void showErrorDialog(String title, String message) {
        SwingUtilities.invokeLater(
                () -> JOptionPane.showMessageDialog(null, message, title, JOptionPane.ERROR_MESSAGE));
    }
}
