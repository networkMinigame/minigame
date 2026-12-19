package networkgame.client.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.awt.GraphicsEnvironment;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.EnumMap;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import networkgame.client.assets.QuitDialogAssets;
import networkgame.client.audio.RecordingAudio;
import networkgame.client.network.Client;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.MessageCodec;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.ServerMsg;
import networkgame.util.Utf8LineReader;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ReconnectControllerTest {
    private ServerSocket serverSocket;
    private Socket originalPeerSocket;
    private Client client;
    private JFrame clientFrame;
    private final AtomicReference<Client> reconnectedClient = new AtomicReference<>();
    private final AtomicReference<JFrame> reconnectedClientFrame = new AtomicReference<>();

    private static QuitDialogAssets quitDialogAssets;

    @BeforeAll
    static void requireDisplay() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless(), "실제 Swing 창을 사용하는 테스트입니다.");
        quitDialogAssets = QuitDialogAssets.load();
    }

    @BeforeEach
    void openOriginalConnection() throws Exception {
        serverSocket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
        serverSocket.setSoTimeout(3000);
        client = new Client(serverSocket.getInetAddress().getHostAddress(), serverSocket.getLocalPort());
        originalPeerSocket = serverSocket.accept();
        client.close();
        SwingUtilities.invokeAndWait(() -> {
            clientFrame = new JFrame();
            clientFrame.pack();
        });
    }

    @AfterEach
    void closeConnections() throws Exception {
        try {
            SwingUtilities.invokeAndWait(() -> {
                if (clientFrame != null) {
                    clientFrame.dispose();
                }
                if (reconnectedClientFrame.get() != null) {
                    reconnectedClientFrame.get().dispose();
                }
            });
        } finally {
            if (reconnectedClient.get() != null) {
                reconnectedClient.get().close();
            }
            if (client != null) {
                client.close();
            }
            if (originalPeerSocket != null) {
                originalPeerSocket.close();
            }
            if (serverSocket != null) {
                serverSocket.close();
            }
        }
    }

    @Test
    @DisplayName("재접속 성공 시 EDT에서 새 클라이언트를 시작하고 같은 이름과 캐릭터로 JOIN한다")
    void startsReconnectedClientWithSameIdentity() throws Exception {
        // given
        ClientMsg.Join join = new ClientMsg.Join("테스트", 2);
        CountDownLatch started = new CountDownLatch(1);
        AtomicBoolean startedOnEdt = new AtomicBoolean();
        ReconnectController reconnect = new ReconnectController(clientFrame, client, connected -> {
            startedOnEdt.set(SwingUtilities.isEventDispatchThread());
            reconnectedClient.set(connected);
            JFrame nextClientFrame = new JFrame();
            reconnectedClientFrame.set(nextClientFrame);
            EnumMap<MiniGameType, Supplier<ScreenController>> gameScreens = new EnumMap<>(MiniGameType.class);
            for (MiniGameType gameType : MiniGameType.values()) {
                gameScreens.put(gameType, TestScreen::new);
            }
            ScreenRouter router = new ScreenRouter(
                    new TestScreen(),
                    TestScreen::new,
                    gameScreens,
                    connected::send,
                    result -> new TestScreen(),
                    new RecordingAudio().player());
            new ClientFrontController(nextClientFrame, connected, join, router, quitDialogAssets, () -> {}).start();
            started.countDown();
            return true;
        });

        // when
        SwingUtilities.invokeAndWait(reconnect::reconnect);
        ClientMsg received;
        try (Socket nextPeer = serverSocket.accept()) {
            nextPeer.setSoTimeout(3000);
            received = MessageCodec.decodeClient(new Utf8LineReader(nextPeer.getInputStream()).readLine());
            boolean clientStarted = started.await(3, TimeUnit.SECONDS);

            // then
            assertThat(clientStarted).isTrue();
            assertThat(startedOnEdt).isTrue();
            assertThat(received).isEqualTo(join);
            SwingUtilities.invokeAndWait(
                    () -> assertThat(clientFrame.isDisplayable()).isFalse());
        }
    }

    @Test
    @DisplayName("재접속 대기 중 기존 창을 닫으면 새 연결을 시작하지 않고 닫는다")
    void closesNewConnectionWhenWindowWasClosed() throws Exception {
        // given
        AtomicInteger starts = new AtomicInteger();
        ReconnectController reconnect = new ReconnectController(clientFrame, client, connected -> {
            starts.incrementAndGet();
            reconnectedClient.set(connected);
            return true;
        });

        // when
        SwingUtilities.invokeAndWait(() -> {
            reconnect.reconnect();
            clientFrame.dispose();
        });
        int received;
        try (Socket nextPeer = serverSocket.accept()) {
            nextPeer.setSoTimeout(3000);
            received = nextPeer.getInputStream().read();
        }

        // then
        assertThat(received).isEqualTo(-1);
        assertThat(starts).hasValue(0);
    }

    private static final class TestScreen implements LoadingScreen {
        @Override
        public void prepareTutorial(MiniGameType gameType, Runnable onFinished) {
            onFinished.run();
        }

        private final JPanel screenPanel = new JPanel();

        @Override
        public JComponent view() {
            return screenPanel;
        }

        @Override
        public String windowTitle() {
            return "재접속 화면";
        }

        @Override
        public void handleServerMessage(ServerMsg serverMsg) {}

        @Override
        public void updateFrame(Set<Direction> pressed) {}
    }
}
