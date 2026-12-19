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

public class ClientMain {
    private static final Logger log = LoggerFactory.getLogger(ClientMain.class);
    private static final String HOST = "localhost";
    private static final int PORT = 12345;
    private static final int JOIN_CHARACTER_PLACEHOLDER = 0;
    private static final String LOADING_BACKGROUND = "map/loading-noticeboard.png";

    private final SoundPlayer soundPlayer;
    private JFrame activeClientFrame;

    ClientMain(SoundPlayer soundPlayer) {
        this.soundPlayer = soundPlayer;
    }

    public static void main(String[] args) {
        String playerName = runOnEdt(() -> {
            FlatLightLaf.setup();
            return NamePrompt.show();
        });
        if (playerName == null) {
            return;
        }
        ClientAssets clientAssets;
        SoundPlayer soundPlayer;
        try {
            clientAssets = loadClientAssets();
            soundPlayer = SoundPlayer.load();
            log.info("클라이언트 에셋 준비 완료");
        } catch (IOException e) {
            log.error("클라이언트 에셋 로딩 실패", e);
            scheduleErrorDialog("에셋 오류", e.getMessage());
            return;
        }

        LobbyWalkArea lobbyWalkArea = LobbyWalkArea.standard();
        Client client;
        try {
            client = new Client(HOST, PORT);
        } catch (IOException e) {
            SwingUtilities.invokeLater(soundPlayer::close);
            log.warn("서버 연결 실패 {}:{}", HOST, PORT, e);
            scheduleErrorDialog("서버 연결", "연결 실패");
            return;
        }

        SwingUtilities.invokeLater(() -> {
            new ClientMain(soundPlayer)
                    .startClient(
                            client,
                            clientAssets,
                            lobbyWalkArea,
                            new ClientMsg.Join(playerName, JOIN_CHARACTER_PLACEHOLDER));
        });
    }

    private boolean startClient(
            Client client, ClientAssets clientAssets, LobbyWalkArea lobbyWalkArea, ClientMsg.Join join) {
        boolean started = startWindow(
                client, clientFrame -> startFrontController(clientFrame, client, clientAssets, lobbyWalkArea, join));
        if (isInitialStartupFailure(started)) {
            JOptionPane.showMessageDialog(null, "화면을 시작하지 못했습니다.", "화면 오류", JOptionPane.ERROR_MESSAGE);
        }
        return started;
    }

    private boolean isInitialStartupFailure(boolean started) {
        return !started && activeClientFrame == null;
    }

    boolean startWindow(Client client, Consumer<JFrame> start) {
        JFrame clientFrame = null;
        boolean started = false;
        try {
            clientFrame = new JFrame();
            start.accept(clientFrame);
            // 새 창이 정상적으로 시작된 뒤에만 이전 창에서 음원 관리를 넘겨받는다.
            installAudio(clientFrame);
            started = true;
            return true;
        } catch (RuntimeException error) {
            log.error("클라이언트 화면 시작 실패 reconnect={}", activeClientFrame != null, error);
            return false;
        } finally {
            if (!started) {
                if (clientFrame != null) clientFrame.dispose();
                client.close();
                if (activeClientFrame == null) soundPlayer.close();
            }
        }
    }

    private void startFrontController(
            JFrame clientFrame,
            Client client,
            ClientAssets clientAssets,
            LobbyWalkArea lobbyWalkArea,
            ClientMsg.Join join) {
        ReconnectController reconnectController = new ReconnectController(
                clientFrame, client, connected -> startClient(connected, clientAssets, lobbyWalkArea, join));
        ScreenRouter screenRouter = createScreenRouter(clientAssets, lobbyWalkArea, client::send);
        new ClientFrontController(clientFrame, client, join, screenRouter, clientAssets.quitDialogAssets(), () -> {
                    soundPlayer.stopAll();
                    reconnectController.showReconnectOptions("서버 연결이 끊겼습니다.");
                })
                .start();
    }

    private ScreenRouter createScreenRouter(
            ClientAssets clientAssets, LobbyWalkArea lobbyWalkArea, Consumer<ClientMsg> send) {
        LobbyController lobbyController = new LobbyController(
                clientAssets.lobbyAssets(), clientAssets.catAssets(), lobbyWalkArea, send, soundPlayer::play);
        EnumMap<MiniGameType, Supplier<ScreenController>> gameScreenFactories = new EnumMap<>(MiniGameType.class);
        // 화면 등록은 WELCOME보다 이르므로 두 게임 모두 LOAD_GAME 때 내 ID를 읽는다.
        gameScreenFactories.put(
                MiniGameType.DODGE,
                () -> new DodgeController(
                        clientAssets.dodgeAssets(),
                        clientAssets.catAssets()::idleSprite,
                        send,
                        lobbyController.localPlayerId(),
                        soundPlayer::play));
        gameScreenFactories.put(
                MiniGameType.TRAIN,
                () -> new TrainController(
                        clientAssets.trainAssets(),
                        clientAssets.catAssets()::sprite,
                        lobbyController.localPlayerId(),
                        send,
                        soundPlayer::play));
        return new ScreenRouter(
                lobbyController,
                () -> new LoadingController(
                        clientAssets.loadingBackground(), clientAssets.tutorialImagesByGameType(), System::nanoTime),
                gameScreenFactories,
                send,
                result -> new ResultController(result, clientAssets.catAssets()::frontFacingSprite),
                soundPlayer);
    }

    void installAudio(JFrame clientFrame) {
        activeClientFrame = clientFrame;
        clientFrame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent event) {
                // 재접속에 성공하면 새 창을 연 다음 이전 창이 닫힌다.
                if (clientFrame.equals(activeClientFrame)) soundPlayer.close();
            }
        });
    }

    private static String runOnEdt(Supplier<String> action) {
        // invokeAndWait는 반환값이 없는 Runnable을 받으므로 EDT에서 얻은 결과를 여기에 담아 호출 스레드로 넘긴다.
        AtomicReference<String> result = new AtomicReference<>();
        try {
            SwingUtilities.invokeAndWait(() -> result.set(action.get()));
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            log.warn("시작 화면 처리 중단", error);
            return null;
        } catch (InvocationTargetException error) {
            log.error("시작 화면 처리 실패", error.getCause());
            return null;
        }
        return result.get();
    }

    private static ClientAssets loadClientAssets() throws IOException {
        return new ClientAssets(
                CatAssets.load(),
                LobbyAssetLoader.load(),
                DodgeAssetLoader.load(),
                TrainAssets.load(),
                QuitDialogAssets.load(),
                ResourceImages.read(LOADING_BACKGROUND),
                Map.of(
                        MiniGameType.TRAIN, ResourceImages.read("tutorial/train-tutorial.png"),
                        MiniGameType.DODGE, ResourceImages.read("tutorial/dodge-tutorial.png")));
    }

    private static void scheduleErrorDialog(String title, String message) {
        SwingUtilities.invokeLater(
                () -> JOptionPane.showMessageDialog(null, message, title, JOptionPane.ERROR_MESSAGE));
    }
}
