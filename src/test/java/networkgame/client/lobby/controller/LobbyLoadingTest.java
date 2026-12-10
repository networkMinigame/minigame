package networkgame.client.lobby.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.awt.GraphicsEnvironment;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import networkgame.client.input.ArrowKeys;
import networkgame.client.loading.view.LoadingView;
import networkgame.client.lobby.view.LobbyView;
import networkgame.client.lobby.view.assets.LobbyAssetLoader;
import networkgame.client.network.Client;
import networkgame.lobby.LobbyWalkArea;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.MessageCodec;
import networkgame.protocol.ServerMsg;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LobbyLoadingTest {
    @Test
    @DisplayName("로딩 화면에서 경기 화면을 준비하고 서버 시작 신호까지 이동을 기다린다")
    void preparesScreenBeforeReportingCompletion() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless(), "Swing 창을 만들 수 있는 환경에서 실행한다");
        // given
        var assets = LobbyAssetLoader.load();
        AtomicReference<LobbyController> controller = new AtomicReference<>();
        try (ServerSocket server = new ServerSocket(0)) {
            Client client = new Client("localhost", server.getLocalPort());
            try (Socket peer = server.accept()) {
                peer.setSoTimeout(10_000);
                BufferedReader reader =
                        new BufferedReader(new InputStreamReader(peer.getInputStream(), StandardCharsets.UTF_8));
                try {
                    SwingUtilities.invokeAndWait(() -> {
                        LobbyController created =
                                new LobbyController(assets, LobbyWalkArea.standard(), client, "모카", 0);
                        controller.set(created);
                        created.show();
                    });
                    assertThat(MessageCodec.decodeClient(reader.readLine())).isInstanceOf(ClientMsg.Join.class);

                    // when
                    SwingUtilities.invokeAndWait(() -> {
                        receive(controller.get(), new ServerMsg.LoadGame(7L));
                        JFrame window = field(controller.get(), "window", JFrame.class);
                        assertThat(window.getContentPane()).isInstanceOf(LoadingView.class);
                    });
                    ClientMsg completion = MessageCodec.decodeClient(reader.readLine());

                    // then
                    assertThat(completion).isEqualTo(new ClientMsg.LoadComplete(7L));
                    SwingUtilities.invokeAndWait(() -> {
                        LobbyController current = controller.get();
                        JFrame window = field(current, "window", JFrame.class);
                        assertThat(window.getContentPane()).isInstanceOf(LobbyView.class);
                        for (Timer timer : field(current, "timers", Timer[].class)) {
                            assertThat(timer.isRunning()).isFalse();
                        }
                        assertThat(field(current, "keys", ArrowKeys.class).pressed())
                                .isEmpty();
                        receive(current, new ServerMsg.Start());
                        for (Timer timer : field(current, "timers", Timer[].class)) {
                            assertThat(timer.isRunning()).isTrue();
                        }
                    });
                } finally {
                    SwingUtilities.invokeAndWait(() -> {
                        if (controller.get() != null) {
                            field(controller.get(), "window", JFrame.class).dispose();
                        }
                    });
                    client.close();
                }
            }
        }
    }

    private static void receive(LobbyController controller, ServerMsg message) {
        try {
            Method method = LobbyController.class.getDeclaredMethod("handle", ServerMsg.class);
            method.setAccessible(true);
            method.invoke(controller, message);
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
    }

    private static <T> T field(LobbyController controller, String name, Class<T> type) {
        try {
            Field field = LobbyController.class.getDeclaredField(name);
            field.setAccessible(true);
            return type.cast(field.get(controller));
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
    }
}
