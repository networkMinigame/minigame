package networkgame.client.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.awt.GraphicsEnvironment;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import networkgame.client.network.Client;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.MessageCodec;
import networkgame.protocol.ServerMsg;
import networkgame.util.Utf8LineReader;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ClientFrontControllerTest {
    private ServerSocket listener;
    private Socket peer;
    private Client client;
    private ClientFrontController controller;
    private JFrame window;
    private RecordingScreen first;

    @BeforeAll
    static void requireDisplay() {
        assumeFalse(GraphicsEnvironment.isHeadless(), "실제 Swing 창을 사용하는 테스트입니다.");
    }

    @BeforeEach
    void openClient() throws Exception {
        listener = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
        client = new Client(listener.getInetAddress().getHostAddress(), listener.getLocalPort());
        peer = listener.accept();
        peer.setSoTimeout(3000);
        SwingUtilities.invokeAndWait(() -> {
            window = new JFrame();
            first = new RecordingScreen("첫 화면");
            controller = new ClientFrontController(window, client, new ClientMsg.Join("테스트", 0), first, () -> {});
            controller.start();
        });
        new Utf8LineReader(peer.getInputStream()).readLine();
    }

    @AfterEach
    void closeClient() throws Exception {
        try {
            if (window != null) {
                SwingUtilities.invokeAndWait(window::dispose);
            }
        } finally {
            if (client != null) {
                client.close();
            }
            if (peer != null) {
                peer.close();
            }
            if (listener != null) {
                listener.close();
            }
        }
    }

    @Test
    @DisplayName("화면 교체 시 창 내용과 서버 메시지 수신 대상이 함께 바뀐다")
    void switchesViewAndMessageRecipientTogether() throws Exception {
        // given
        RecordingScreen next = new RecordingScreen("다음 화면");
        ServerMsg.Left message = new ServerMsg.Left(2);

        // when
        SwingUtilities.invokeAndWait(() -> controller.switchToScreen(next));
        peer.getOutputStream().write((MessageCodec.encode(message) + "\n").getBytes(StandardCharsets.UTF_8));
        peer.getOutputStream().flush();
        boolean messageArrived = next.messageReceived.await(3, TimeUnit.SECONDS);

        // then
        assertThat(messageArrived).isTrue();
        SwingUtilities.invokeAndWait(() -> {
            assertThat(window.getContentPane()).isSameAs(next.view());
            assertThat(window.getTitle()).isEqualTo("다음 화면");
            assertThat(first.messages).isEmpty();
            assertThat(next.messages).containsExactly(message);
            assertThat(next.messageHandledOnEdt).isTrue();
        });
    }

    @Test
    @DisplayName("화면 교체 후 프레임 갱신과 입력 전송은 새 화면에만 전달한다")
    void sendsFramesAndInputOnlyToCurrentScreen() throws Exception {
        // given
        RecordingScreen next = new RecordingScreen("다음 화면");

        // when
        SwingUtilities.invokeAndWait(() -> {
            controller.switchToScreen(next);
            first.frames = 0;
            first.inputSends = 0;
        });
        boolean frameArrived = next.frameReceived.await(3, TimeUnit.SECONDS);
        boolean inputArrived = next.inputReceived.await(3, TimeUnit.SECONDS);

        // then
        assertThat(frameArrived).isTrue();
        assertThat(inputArrived).isTrue();
        SwingUtilities.invokeAndWait(() -> {
            assertThat(first.frames).isZero();
            assertThat(first.inputSends).isZero();
            assertThat(next.frames).isPositive();
            assertThat(next.inputSends).isPositive();
        });
    }

    @Test
    @DisplayName("창을 닫으면 현재 화면과 관계없이 서버 연결을 닫는다")
    void closesConnectionWhenWindowCloses() throws Exception {
        // given
        SwingUtilities.invokeAndWait(() -> controller.switchToScreen(new RecordingScreen("다음 화면")));

        // when
        SwingUtilities.invokeAndWait(window::dispose);
        int received = peer.getInputStream().read();

        // then
        assertThat(received).isEqualTo(-1);
    }

    private static final class RecordingScreen implements ScreenController {
        private final JPanel view = new JPanel();
        private final String title;
        private final List<ServerMsg> messages = new ArrayList<>();
        private final CountDownLatch messageReceived = new CountDownLatch(1);
        private final CountDownLatch frameReceived = new CountDownLatch(1);
        private final CountDownLatch inputReceived = new CountDownLatch(1);
        private boolean messageHandledOnEdt;
        private int frames;
        private int inputSends;

        private RecordingScreen(String title) {
            this.title = title;
        }

        @Override
        public JComponent view() {
            return view;
        }

        @Override
        public String windowTitle() {
            return title;
        }

        @Override
        public void handle(ServerMsg message) {
            messages.add(message);
            messageHandledOnEdt = SwingUtilities.isEventDispatchThread();
            messageReceived.countDown();
        }

        @Override
        public void updateFrame(Set<Direction> pressed) {
            frames++;
            frameReceived.countDown();
        }

        @Override
        public void sendPendingInput() {
            inputSends++;
            inputReceived.countDown();
        }
    }
}
