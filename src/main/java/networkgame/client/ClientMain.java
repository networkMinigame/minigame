package networkgame.client;

import com.formdev.flatlaf.FlatLightLaf;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import networkgame.client.assets.CatAssets;
import networkgame.client.assets.ClientAssets;
import networkgame.client.assets.QuitDialogAssets;
import networkgame.client.assets.ResourceImages;
import networkgame.client.controller.ClientFrontController;
import networkgame.client.controller.ReconnectController;
import networkgame.client.controller.ScreenController;
import networkgame.client.controller.ScreenRouter;
import networkgame.client.controller.ScreenType;
import networkgame.client.dodge.controller.DodgeController;
import networkgame.client.dodge.view.assets.DodgeAssetLoader;
import networkgame.client.loading.controller.LoadingController;
import networkgame.client.lobby.controller.LobbyController;
import networkgame.client.lobby.view.assets.LobbyAssetLoader;
import networkgame.client.minigame.train.controller.TrainController;
import networkgame.client.minigame.train.view.assets.TrainAssets;
import networkgame.client.network.Client;
import networkgame.client.result.controller.ResultController;
import networkgame.lobby.LobbyWalkArea;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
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
    private static final int CHARACTER_INDEX = 0;
    private static final String LOADING_BACKGROUND = "map/loading-noticeboard.png";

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
        try {
            assets = new ClientAssets(
                    CatAssets.load(),
                    LobbyAssetLoader.load(),
                    DodgeAssetLoader.load(),
                    TrainAssets.load(),
                    QuitDialogAssets.load(),
                    ResourceImages.read(LOADING_BACKGROUND));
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
            log.warn("서버 연결 실패 {}:{}", HOST, PORT, e);
            showErrorDialog("서버 연결", "연결 실패");
            return;
        }

        SwingUtilities.invokeLater(() -> {
            startClient(client, assets, walkArea, new ClientMsg.Join(playerName, CHARACTER_INDEX));
        });
    }

    private static void startClient(Client client, ClientAssets assets, LobbyWalkArea walkArea, ClientMsg.Join join) {
        JFrame window = new JFrame();
        ReconnectController reconnect =
                new ReconnectController(window, client, connected -> startClient(connected, assets, walkArea, join));
        LobbyController lobby = new LobbyController(assets.lobby(), assets.cats(), walkArea, client::send);
        Map<ScreenType, Supplier<ScreenController>> screenFactories = Map.of(
                ScreenType.LOBBY, () -> lobby,
                ScreenType.LOADING, () -> new LoadingController(assets.loadingBackground(), System.nanoTime()));
        EnumMap<MiniGameType, Supplier<ScreenController>> gameScreenFactories = new EnumMap<>(MiniGameType.class);
        gameScreenFactories.put(
                MiniGameType.DODGE,
                () -> new DodgeController(
                        assets.dodge(),
                        (character, direction) -> assets.cats().sprite(character, direction, false, 0),
                        client::send));
        // LOAD_GAME 때 만들어지므로 WELCOME으로 받은 내 ID가 이미 있다.
        gameScreenFactories.put(
                MiniGameType.TRAIN,
                () -> new TrainController(assets.train(), assets.cats()::sprite, lobby.localPlayerId(), client::send));
        ScreenRouter screenRouter = new ScreenRouter(
                screenFactories,
                gameScreenFactories,
                client::send,
                result -> new ResultController(
                        result, character -> assets.cats().sprite(character, Direction.DOWN, false, 0)));
        new ClientFrontController(
                        window,
                        client,
                        join,
                        screenRouter,
                        assets.quitDialog(),
                        () -> reconnect.showReconnectOptions("서버 연결이 끊겼습니다."))
                .start();
    }

    // 대화상자도 Swing 화면이라 EDT에서 띄운다.
    private static void showErrorDialog(String title, String message) {
        SwingUtilities.invokeLater(
                () -> JOptionPane.showMessageDialog(null, message, title, JOptionPane.ERROR_MESSAGE));
    }
}
