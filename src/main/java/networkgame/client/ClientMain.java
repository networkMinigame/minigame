package networkgame.client;

import com.formdev.flatlaf.FlatLightLaf;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import networkgame.client.assets.ClientAssets;
import networkgame.client.controller.ClientFrontController;
import networkgame.client.controller.ReconnectController;
import networkgame.client.controller.ScreenRouter;
import networkgame.client.dodge.controller.DodgeController;
import networkgame.client.dodge.view.assets.DodgeAssetLoader;
import networkgame.client.lobby.controller.LobbyController;
import networkgame.client.lobby.view.assets.LobbyAssetLoader;
import networkgame.client.lobby.view.assets.LobbyAssets;
import networkgame.client.network.Client;
import networkgame.lobby.LobbyWalkArea;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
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
            LobbyAssets lobbyAssets = LobbyAssetLoader.load();
            assets = new ClientAssets(lobbyAssets, DodgeAssetLoader.load(lobbyAssets.arena()));
            log.info("클라이언트 에셋 준비 완료");
        } catch (IOException e) {
            log.error("클라이언트 에셋 로딩 실패", e);
            showError("에셋 오류", e.getMessage());
            return;
        }

        LobbyWalkArea walkArea = LobbyWalkArea.standard();
        Client client;
        try {
            client = new Client(HOST, PORT);
        } catch (IOException e) {
            log.warn("서버 연결 실패 {}:{}", HOST, PORT, e);
            showError("서버 연결", "연결 실패");
            return;
        }

        SwingUtilities.invokeLater(() -> {
            startClient(client, assets, walkArea, new ClientMsg.Join(playerName, CHARACTER_INDEX));
        });
    }

    private static void startClient(Client client, ClientAssets assets, LobbyWalkArea walkArea, ClientMsg.Join join) {
        JFrame window = new JFrame();
        LobbyController lobby = new LobbyController(assets.lobby(), walkArea, client::send);
        ReconnectController reconnect =
                new ReconnectController(window, client, connected -> startClient(connected, assets, walkArea, join));
        ClientFrontController front =
                new ClientFrontController(window, client, () -> reconnect.showReconnectOptions("서버 연결이 끊겼습니다."));
        new ScreenRouter(
                        lobby,
                        () -> new DodgeController(
                                assets.dodge(),
                                character -> assets.lobby().sprite(character, Direction.DOWN, false, 0)),
                        client::send,
                        front)
                .start(client, join);
    }

    // 대화상자도 Swing 화면이라 EDT에서 띄운다.
    private static void showError(String title, String message) {
        SwingUtilities.invokeLater(
                () -> JOptionPane.showMessageDialog(null, message, title, JOptionPane.ERROR_MESSAGE));
    }
}
