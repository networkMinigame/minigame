package networkgame.client.lobby.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.BorderLayout;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import networkgame.client.lobby.view.assets.LobbyAssetLoader;
import networkgame.client.lobby.view.assets.LobbyAssets;
import networkgame.lobby.LobbyWalkArea;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.ServerMsg;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LobbyControllerTest {
    private static LobbyAssets assets;
    private LobbyController controller;
    private JButton startButton;
    private final List<ClientMsg> sent = new ArrayList<>();

    @BeforeAll
    static void loadAssets() throws IOException {
        assets = LobbyAssetLoader.load();
    }

    @BeforeEach
    void createLobby() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            controller = new LobbyController(assets, LobbyWalkArea.standard(), sent::add);
            JPanel content = (JPanel) controller.view();
            startButton = (JButton) ((BorderLayout) content.getLayout()).getLayoutComponent(BorderLayout.SOUTH);
        });
    }

    @Test
    @DisplayName("입장 후 시작 버튼을 누르면 전송 함수에 시작 요청을 전달한다")
    void sendsStartRequest() throws Exception {
        // given
        SwingUtilities.invokeAndWait(() -> controller.handleServerMessage(new ServerMsg.Welcome(0, List.of())));

        // when
        SwingUtilities.invokeAndWait(startButton::doClick);

        // then
        assertThat(sent).containsExactly(new ClientMsg.StartRequest());
    }

    @Test
    @DisplayName("로딩 취소 후 로비의 제목과 시작 버튼을 복구한다")
    void resumesLobbyAfterLoadingCancelled() throws Exception {
        // given
        SwingUtilities.invokeAndWait(() -> {
            controller.handleServerMessage(new ServerMsg.Welcome(0, List.of()));
            controller.deactivate();
        });

        // when
        SwingUtilities.invokeAndWait(() -> controller.handleServerMessage(new ServerMsg.LoadingCancelled(1)));

        // then
        SwingUtilities.invokeAndWait(() -> {
            assertThat(controller.windowTitle()).isEqualTo("미니게임 · 로비");
            assertThat(startButton.getText()).isEqualTo("게임 시작");
            assertThat(startButton.isEnabled()).isTrue();
        });
    }

    @Test
    @DisplayName("로비를 비활성화하면 추가 시작 요청을 누를 수 없다")
    void disablesStartWhenDeactivated() throws Exception {
        // given
        SwingUtilities.invokeAndWait(() -> controller.handleServerMessage(new ServerMsg.Welcome(0, List.of())));

        // when
        SwingUtilities.invokeAndWait(controller::deactivate);

        // then
        SwingUtilities.invokeAndWait(() -> assertThat(startButton.isEnabled()).isFalse());
    }
}
