package networkgame.client.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.awt.GraphicsEnvironment;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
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

class ClientFrontControllerTest {
    private ServerSocket serverSocket;
    private Socket peerSocket;
    private Client client;
    private JFrame clientFrame;
    private RecordingScreen initialRecordingScreen;
    private RecordingScreen loadingRecordingScreen;
    private RecordingScreen gameRecordingScreen;
    private int gameCreations;
    private boolean failPreparation;
    private Utf8LineReader utf8LineReader;
    private static QuitDialogAssets quitDialogAssets;

    @BeforeAll
    static void requireDisplay() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless(), "실제 Swing 창을 사용하는 테스트입니다.");
        quitDialogAssets = QuitDialogAssets.load();
    }

    @BeforeEach
    void openClient() throws Exception {
        serverSocket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
        client = new Client(serverSocket.getInetAddress().getHostAddress(), serverSocket.getLocalPort());
        peerSocket = serverSocket.accept();
        peerSocket.setSoTimeout(3000);
        SwingUtilities.invokeAndWait(() -> {
            clientFrame = new JFrame();
            initialRecordingScreen = new RecordingScreen("첫 화면");
            loadingRecordingScreen = new RecordingScreen("로딩 화면");
            EnumMap<MiniGameType, Supplier<ScreenController>> gameFactories = new EnumMap<>(MiniGameType.class);
            gameFactories.put(MiniGameType.DODGE, () -> {
                if (failPreparation) throw new IllegalStateException("화면 준비 실패");
                gameCreations++;
                gameRecordingScreen = new RecordingScreen("경기 화면");
                return gameRecordingScreen;
            });
            gameFactories.put(MiniGameType.TRAIN, () -> new RecordingScreen("열차 화면"));
            ScreenRouter router = new ScreenRouter(
                    initialRecordingScreen,
                    () -> loadingRecordingScreen,
                    gameFactories,
                    client::send,
                    result -> new RecordingScreen("결과 화면"),
                    new RecordingAudio().player());
            new ClientFrontController(
                            clientFrame, client, new ClientMsg.Join("테스트", 0), router, quitDialogAssets, () -> {})
                    .start();
        });
        utf8LineReader = new Utf8LineReader(peerSocket.getInputStream());
        utf8LineReader.readLine();
    }

    @AfterEach
    void closeClient() throws Exception {
        try {
            if (clientFrame != null) {
                SwingUtilities.invokeAndWait(clientFrame::dispose);
            }
        } finally {
            if (client != null) {
                client.close();
            }
            if (peerSocket != null) {
                peerSocket.close();
            }
            if (serverSocket != null) {
                serverSocket.close();
            }
        }
    }

    @Test
    @DisplayName("경기 중 퇴장을 로비와 경기 양쪽에 반영하고 경기 화면을 유지한다")
    void forwardsDepartureToLobbyAndGame() throws Exception {
        // given
        sendAndWaitForEdt(new ServerMsg.LoadGame(1, MiniGameType.DODGE), new ServerMsg.Start(List.of()));
        RecordingScreen next = gameRecordingScreen;
        SwingUtilities.invokeAndWait(() -> next.messages.clear());
        ServerMsg.Left message = new ServerMsg.Left(2);

        // when
        sendAndWaitForEdt(message);

        // then
        SwingUtilities.invokeAndWait(() -> {
            assertThat(clientFrame.getContentPane()).isSameAs(next.view());
            assertThat(clientFrame.getTitle()).isEqualTo("경기 화면");
            assertThat(initialRecordingScreen.messages).containsExactly(message);
            assertThat(clientFrame.getLayeredPane().getComponentsInLayer(javax.swing.JLayeredPane.PALETTE_LAYER))
                    .anyMatch(component -> component instanceof javax.swing.JLabel label
                            && label.getText().contains("나갔습니다"));
            assertThat(next.messages).containsExactly(message);
            assertThat(next.messageHandledOnEdt).isTrue();
        });
    }

    @Test
    @DisplayName("화면 교체 후 프레임 갱신과 입력 전송은 새 화면에만 전달한다")
    void sendsFramesAndInputOnlyToCurrentScreen() throws Exception {
        // given
        sendAndWaitForEdt(new ServerMsg.LoadGame(1, MiniGameType.DODGE));
        RecordingScreen next = gameRecordingScreen;

        // when
        sendAndWaitForEdt(new ServerMsg.Start(List.of()));
        SwingUtilities.invokeAndWait(() -> {
            initialRecordingScreen.frames = 0;
            initialRecordingScreen.inputSends = 0;
        });
        boolean frameArrived = next.frameReceived.await(3, TimeUnit.SECONDS);
        boolean inputArrived = next.inputReceived.await(3, TimeUnit.SECONDS);

        // then
        assertThat(frameArrived).isTrue();
        assertThat(inputArrived).isTrue();
        SwingUtilities.invokeAndWait(() -> {
            assertThat(initialRecordingScreen.frames).isZero();
            assertThat(initialRecordingScreen.inputSends).isZero();
            assertThat(next.frames).isPositive();
            assertThat(next.inputSends).isPositive();
        });
    }

    @Test
    @DisplayName("창을 닫으면 현재 화면과 관계없이 서버 연결을 닫는다")
    void closesConnectionWhenWindowCloses() throws Exception {
        // given
        sendAndWaitForEdt(new ServerMsg.LoadGame(1, MiniGameType.DODGE), new ServerMsg.Start(List.of()));

        // when
        SwingUtilities.invokeAndWait(clientFrame::dispose);
        int received = peerSocket.getInputStream().read();

        // then
        assertThat(received).isEqualTo(-1);
    }

    @Test
    @DisplayName("LOAD_GAME에서 로딩 화면을 띄우고 경기 화면을 준비한 뒤 같은 loadingId로 완료를 보낸다")
    void preparesGameBeforeAcknowledgingLoad() throws Exception {
        // when
        List<ClientMsg> replies = sendAndWaitForEdt(new ServerMsg.LoadGame(5, MiniGameType.DODGE));

        // then
        assertThat(replies).containsExactly(new ClientMsg.LoadComplete(5));
        SwingUtilities.invokeAndWait(() -> {
            assertThat(clientFrame.getContentPane()).isSameAs(loadingRecordingScreen.view());
            assertThat(gameRecordingScreen.messages).isEmpty();
            assertThat(gameCreations).isEqualTo(1);
        });
    }

    @Test
    @DisplayName("START는 화면을 새로 만들지 않고 준비한 경기 화면에 전달한다")
    void startsPreparedScreen() throws Exception {
        // given
        sendAndWaitForEdt(new ServerMsg.LoadGame(1, MiniGameType.DODGE));
        ServerMsg.Start start = new ServerMsg.Start(List.of());

        // when
        sendAndWaitForEdt(start);

        // then
        SwingUtilities.invokeAndWait(() -> {
            assertThat(clientFrame.getContentPane()).isSameAs(gameRecordingScreen.view());
            assertThat(gameCreations).isEqualTo(1);
            assertThat(gameRecordingScreen.messages).containsExactly(start);
            assertThat(initialRecordingScreen.messages).isEmpty();
            assertThat(gameRecordingScreen.messageHandledOnEdt).isTrue();
        });
    }

    @Test
    @DisplayName("중복 LOAD_GAME은 화면과 완료 알림을 다시 만들지 않는다")
    void ignoresDuplicateLoad() throws Exception {
        // given
        sendAndWaitForEdt(new ServerMsg.LoadGame(1, MiniGameType.DODGE));

        // when
        List<ClientMsg> replies = sendAndWaitForEdt(new ServerMsg.LoadGame(1, MiniGameType.DODGE));

        // then
        assertThat(replies).isEmpty();
        SwingUtilities.invokeAndWait(() -> assertThat(gameCreations).isEqualTo(1));
    }

    @Test
    @DisplayName("중복 START는 경기 화면에 다시 전달하지 않는다")
    void ignoresDuplicateStart() throws Exception {
        // given
        ServerMsg.Start start = new ServerMsg.Start(List.of());
        sendAndWaitForEdt(new ServerMsg.LoadGame(1, MiniGameType.DODGE), start);

        // when
        sendAndWaitForEdt(start);

        // then
        SwingUtilities.invokeAndWait(
                () -> assertThat(gameRecordingScreen.messages).containsExactly(start));
    }

    @Test
    @DisplayName("로딩 취소 시 로비로 복귀하고 로딩 중 받은 퇴장을 반영한다")
    void returnsToLobbyWithDepartures() throws Exception {
        // given
        ServerMsg.Left left = new ServerMsg.Left(2);
        sendAndWaitForEdt(new ServerMsg.LoadGame(1, MiniGameType.DODGE), left);
        ServerMsg.LoadingCancelled cancelled = new ServerMsg.LoadingCancelled(1);

        // when
        sendAndWaitForEdt(cancelled);

        // then
        SwingUtilities.invokeAndWait(() -> {
            assertThat(clientFrame.getContentPane()).isSameAs(initialRecordingScreen.view());
            assertThat(initialRecordingScreen.messages).containsExactly(left, cancelled);
            assertThat(loadingRecordingScreen.messages).containsExactly(left);
            assertThat(gameRecordingScreen.messages).isEmpty();
        });
    }

    @Test
    @DisplayName("현재 로딩과 다른 취소 알림은 경기 화면을 바꾸지 않는다")
    void ignoresStaleCancellation() throws Exception {
        // given
        sendAndWaitForEdt(new ServerMsg.LoadGame(2, MiniGameType.DODGE));

        // when
        sendAndWaitForEdt(new ServerMsg.LoadingCancelled(1));

        // then
        SwingUtilities.invokeAndWait(
                () -> assertThat(clientFrame.getContentPane()).isSameAs(loadingRecordingScreen.view()));
    }

    @Test
    @DisplayName("화면 준비에 실패하면 완료 알림을 보내지 않는다")
    void doesNotAcknowledgeFailedPreparation() throws Exception {
        // given
        SwingUtilities.invokeAndWait(() -> failPreparation = true);

        // when
        List<ClientMsg> replies = sendAndWaitForEdt(new ServerMsg.LoadGame(1, MiniGameType.DODGE));

        // then
        assertThat(replies).isEmpty();
    }

    private List<ClientMsg> sendAndWaitForEdt(ServerMsg... messages) throws Exception {
        for (ServerMsg message : messages) {
            peerSocket.getOutputStream().write((MessageCodec.encode(message) + "\n").getBytes(StandardCharsets.UTF_8));
        }
        peerSocket
                .getOutputStream()
                .write((MessageCodec.encode(new ServerMsg.Ping(123)) + "\n").getBytes(StandardCharsets.UTF_8));
        peerSocket.getOutputStream().flush();
        List<ClientMsg> replies = readUntilPong();
        SwingUtilities.invokeAndWait(() -> {});
        peerSocket
                .getOutputStream()
                .write((MessageCodec.encode(new ServerMsg.Ping(124)) + "\n").getBytes(StandardCharsets.UTF_8));
        peerSocket.getOutputStream().flush();
        replies.addAll(readUntilPong());
        return replies;
    }

    private List<ClientMsg> readUntilPong() throws Exception {
        List<ClientMsg> replies = new ArrayList<>();
        while (true) {
            ClientMsg reply = MessageCodec.decodeClient(utf8LineReader.readLine());
            if (reply instanceof ClientMsg.Pong) return replies;
            replies.add(reply);
        }
    }

    private static final class RecordingScreen implements LoadingScreen {
        @Override
        public void prepareTutorial(MiniGameType gameType, Runnable onFinished) {
            onFinished.run();
        }

        private final JPanel screenPanel = new JPanel();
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
            return screenPanel;
        }

        @Override
        public String windowTitle() {
            return title;
        }

        @Override
        public void handleServerMessage(ServerMsg serverMsg) {
            messages.add(serverMsg);
            messageHandledOnEdt = SwingUtilities.isEventDispatchThread();
            messageReceived.countDown();
        }

        @Override
        public void updateFrame(Set<Direction> pressed) {
            frames++;
            frameReceived.countDown();
        }

        @Override
        public void sendPendingInput(Set<Direction> pressed) {
            inputSends++;
            inputReceived.countDown();
        }
    }
}
