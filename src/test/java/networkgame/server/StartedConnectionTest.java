package networkgame.server;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.MessageCodec;
import networkgame.protocol.RejectReason;
import networkgame.protocol.ServerMsg;
import networkgame.util.Utf8LineReader;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(15)
class StartedConnectionTest {
    @Test
    @DisplayName("START 직후 소켓을 닫으면 남은 참가자가 LEFT를 받는다")
    void notifiesRemainingPlayerAfterDisconnect() throws Exception {
        // given
        try (StartedServer game = new StartedServer()) {
            // when
            game.firstSocket.close();
            ServerMsg.Left left = receive(game.secondSocket, game.secondUtf8LineReader, ServerMsg.Left.class);

            // then
            assertThat(left.id()).isEqualTo(game.firstPlayerId);
        }
    }

    @Test
    @DisplayName("START 직후 연결이 끊겨도 서버는 새 입장을 거절하고 연결을 닫는다")
    void acceptsJoinAfterDisconnect() throws Exception {
        // given
        try (StartedServer game = new StartedServer()) {
            game.firstSocket.close();
            receive(game.secondSocket, game.secondUtf8LineReader, ServerMsg.Left.class);
            try (Socket newcomer = new Socket("127.0.0.1", game.port)) {
                newcomer.setSoTimeout(3_000);
                Utf8LineReader input = new Utf8LineReader(newcomer.getInputStream());

                // when
                send(newcomer, new ClientMsg.Join("별", 2));
                ServerMsg.Reject reject = receive(newcomer, input, ServerMsg.Reject.class);
                String nextLine = input.readLine();

                // then
                assertThat(reject.reason()).isEqualTo(RejectReason.GAME_STARTED);
                assertThat(nextLine).isNull();
            }
        }
    }

    private static void send(Socket socket, ClientMsg message) throws IOException {
        socket.getOutputStream().write((MessageCodec.encode(message) + "\n").getBytes(UTF_8));
        socket.getOutputStream().flush();
    }

    private static <T extends ServerMsg> T receive(Socket socket, Utf8LineReader input, Class<T> expected)
            throws IOException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (System.nanoTime() < deadline) {
            String line = input.readLine();
            if (line == null) {
                throw new IOException("기대한 응답 전에 연결 종료: " + expected.getSimpleName());
            }
            ServerMsg message = MessageCodec.decodeServer(line);
            if (message instanceof ServerMsg.Ping ping) {
                send(socket, new ClientMsg.Pong(ping.t()));
            } else if (expected.isInstance(message)) {
                return expected.cast(message);
            } else if (!isUnrelatedToConnection(message)) {
                throw new IOException("예상하지 않은 응답: " + message);
            }
        }
        throw new IOException("응답 시간 초과: " + expected.getSimpleName());
    }

    // 경기 종류는 무작위로 정해지므로, 종류마다 다른 경기 상태 메시지는 연결 확인과 상관없이 건너뛴다.
    private static boolean isUnrelatedToConnection(ServerMsg message) {
        return switch (message) {
            case ServerMsg.ReadyState readyState -> true;
            case ServerMsg.GameMoveState gameMoveState -> true;
            case ServerMsg.DogWaveState dogWaveState -> true;
            case ServerMsg.TrainPassengers trainPassengers -> true;
            default -> false;
        };
    }

    /** 준비 목록이 {@code count}명이 될 때까지 READY_STATE를 읽는다. 앞서 온 입장 때의 READY_STATE는 건너뛴다. */
    private static void awaitReadyCount(Socket socket, Utf8LineReader input, int count) throws IOException {
        ServerMsg.ReadyState state;
        do {
            state = receive(socket, input, ServerMsg.ReadyState.class);
        } while (state.readyIds().size() < count);
    }

    private static final class StartedServer implements AutoCloseable {
        private final Server server = new Server(0);
        private final ExecutorService serverExecutor = Executors.newSingleThreadExecutor();
        private final List<Socket> sockets = new ArrayList<>();
        private final Future<?> serverTask;
        private final int port;
        private Socket firstSocket;
        private Socket secondSocket;
        private Utf8LineReader secondUtf8LineReader;
        private int firstPlayerId;

        private StartedServer() throws Exception {
            serverTask = serverExecutor.submit(() -> {
                server.start();
                return null;
            });
            try {
                port = server.awaitListening();
                firstSocket = connect();
                Utf8LineReader firstInput = new Utf8LineReader(firstSocket.getInputStream());
                send(firstSocket, new ClientMsg.Join("모카", 0));
                firstPlayerId = receive(firstSocket, firstInput, ServerMsg.Welcome.class)
                        .id();
                secondSocket = connect();
                secondUtf8LineReader = new Utf8LineReader(secondSocket.getInputStream());
                send(secondSocket, new ClientMsg.Join("구름", 1));
                receive(secondSocket, secondUtf8LineReader, ServerMsg.Welcome.class);
                receive(firstSocket, firstInput, ServerMsg.Joined.class);
                send(secondSocket, new ClientMsg.Ready(true));
                awaitReadyCount(firstSocket, firstInput, 2);
                send(firstSocket, new ClientMsg.StartRequest());
                long loadingId = receive(firstSocket, firstInput, ServerMsg.LoadGame.class)
                        .loadingId();
                receive(secondSocket, secondUtf8LineReader, ServerMsg.LoadGame.class);
                send(firstSocket, new ClientMsg.LoadComplete(loadingId));
                send(secondSocket, new ClientMsg.LoadComplete(loadingId));
                receive(firstSocket, firstInput, ServerMsg.Start.class);
                receive(secondSocket, secondUtf8LineReader, ServerMsg.Start.class);
            } catch (Exception error) {
                close();
                throw error;
            }
        }

        private Socket connect() throws IOException {
            Socket socket = new Socket("127.0.0.1", port);
            sockets.add(socket);
            socket.setSoTimeout(3_000);
            return socket;
        }

        @Override
        public void close() throws Exception {
            try {
                for (Socket socket : sockets) {
                    socket.close();
                }
            } finally {
                server.close();
                try {
                    serverTask.get(3, TimeUnit.SECONDS);
                } finally {
                    serverExecutor.shutdownNow();
                }
            }
        }
    }
}
