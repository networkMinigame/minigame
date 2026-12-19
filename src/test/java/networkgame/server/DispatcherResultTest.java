package networkgame.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.GameStanding;
import networkgame.protocol.MessageCodec;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.PlayerInfo;
import networkgame.protocol.ServerMsg;
import networkgame.server.session.Session;
import networkgame.util.Utf8LineReader;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DispatcherResultTest {
    private static final long EXPECTED_RESULT_DISPLAY_MILLIS = 5_000;
    private static final long RESULT_TICK_MILLIS = 33;
    private static final long RESULT_DISPLAY_END_AFTER_DEPARTURE = RESULT_TICK_MILLIS + EXPECTED_RESULT_DISPLAY_MILLIS;
    private static final long DODGE_WAVE_INTERVAL_MILLIS = 3_000;
    private static final int WAVES_UNTIL_BOTH_PLAYERS_FALL = 3;

    @AutoClose
    private final DispatcherFixture dispatcherFixture = new DispatcherFixture();

    @Test
    @DisplayName("같은 주기에 전원이 퇴장하면 경기 상태를 정리하고 새 참가자를 받는다")
    void returnsToLobbyWhenEveryoneLeavesInOneTick() {
        // given
        dispatcherFixture.startGameAtZero(100, 200);
        dispatcherFixture.sessionManager.leave(100);
        dispatcherFixture.sessionManager.leave(200);
        dispatcherFixture.dispatcherLoop.tick(RESULT_TICK_MILLIS);

        // when
        List<ServerMsg> received = dispatcherFixture.joinAt(900, "새참가자", 0, RESULT_TICK_MILLIS + 1);

        // then
        assertThat(received).filteredOn(ServerMsg.Welcome.class::isInstance).hasSize(1);
    }

    @Test
    @DisplayName("결과 단계에서 마지막 참가자가 나가도 경기 상태를 정리하고 새 참가자를 받는다")
    void returnsToLobbyWhenWinnerLeavesResultPhase() {
        // given
        dispatcherFixture.startGameAtZero(100, 200);
        dispatcherFixture.sessionManager.leave(200);
        dispatcherFixture.dispatcherLoop.tick(RESULT_TICK_MILLIS);

        dispatcherFixture.sessionManager.leave(100);
        dispatcherFixture.dispatcherLoop.tick(2 * RESULT_TICK_MILLIS);

        // when
        List<ServerMsg> received = dispatcherFixture.joinAt(900, "새참가자", 0, 2 * RESULT_TICK_MILLIS + 1);

        // then
        assertThat(received).filteredOn(ServerMsg.Welcome.class::isInstance).hasSize(1);
    }

    @Test
    @DisplayName("연결이 남은 참가자에게만 결과를 전송한다")
    void sendsFinalResultOnlyToConnectedParticipant() {
        // given
        List<ServerMsg> unjoined = dispatcherFixture.connect(900);
        dispatcherFixture.startGameAtZero(100, 200, 300);
        dispatcherFixture.sessionManager.leave(200);
        dispatcherFixture.sessionManager.leave(300);

        // when
        dispatcherFixture.dispatcherLoop.tick(RESULT_TICK_MILLIS);

        // then
        assertThat(dispatcherFixture.messages(100)).anyMatch(ServerMsg.GameResult.class::isInstance);
        assertThat(dispatcherFixture.messages(200)).noneMatch(ServerMsg.GameResult.class::isInstance);
        assertThat(dispatcherFixture.messages(300)).noneMatch(ServerMsg.GameResult.class::isInstance);
        assertThat(unjoined).noneMatch(ServerMsg.GameResult.class::isInstance);
    }

    @Test
    @DisplayName("동시에 탈락한 두 클라이언트가 각자 TCP로 같은 공동 순위를 한 번만 받는다")
    void sendsSameFinalResultOnceToBothClients() throws IOException {
        // given
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (DispatcherFixture game = new DispatcherFixture(diceForDownwardWavesThroughBothPlayers());
                ServerSocket listener = new ServerSocket(0, 2, loopback);
                Socket first = new Socket(loopback, listener.getLocalPort());
                Socket second = new Socket(loopback, listener.getLocalPort())) {
            game.startGameAtZero(100, 200);
            first.setSoTimeout(3_000);
            second.setSoTimeout(3_000);
            try {
                new Session(listener.accept(), 100, game.sessionManager).start();
                new Session(listener.accept(), 200, game.sessionManager).start();

                // when
                long resultAt = WAVES_UNTIL_BOTH_PLAYERS_FALL * DODGE_WAVE_INTERVAL_MILLIS;
                for (long time = DODGE_WAVE_INTERVAL_MILLIS; time <= resultAt; time += DODGE_WAVE_INTERVAL_MILLIS) {
                    game.sessionManager.receive(100, new ClientMsg.Pong(0));
                    game.sessionManager.receive(200, new ClientMsg.Pong(0));
                    game.dispatcherLoop.tick(time);
                }
                game.dispatcherLoop.tick(resultAt + EXPECTED_RESULT_DISPLAY_MILLIS);

                // then
                ServerMsg.GameResult expected = new ServerMsg.GameResult(
                        MiniGameType.DODGE,
                        List.of(new GameStanding(0, "참가자0", 0, 2), new GameStanding(1, "참가자1", 1, 2)));
                assertThat(readResultsBeforeNextGame(first)).containsExactly(expected);
                assertThat(readResultsBeforeNextGame(second)).containsExactly(expected);
            } finally {
                game.sessionManager.closeAll();
            }
        }
    }

    private static List<ServerMsg.GameResult> readResultsBeforeNextGame(Socket client) throws IOException {
        Utf8LineReader input = new Utf8LineReader(client.getInputStream());
        List<ServerMsg.GameResult> results = new ArrayList<>();
        // 같은 전송 큐에서 뒤이어 오는 LOAD_GAME까지 읽는다.
        for (String line = input.readLine(); line != null; line = input.readLine()) {
            switch (MessageCodec.decodeServer(line)) {
                case ServerMsg.GameResult result -> results.add(result);
                case ServerMsg.LoadGame next -> {
                    return results;
                }
                default -> {}
            }
        }
        throw new IOException("다음 경기 로딩을 받기 전에 연결이 종료됐다.");
    }

    /** 돌진 피하기를 선택한 뒤 두 시작 위치를 지나는 열로 웨이브를 보낸다. */
    private static Random diceForDownwardWavesThroughBothPlayers() {
        int gameSelectionDraws = 1;
        int laneAndSpeedDrawsPerDog = 2;
        int dogsPerWave = 3;
        int drawsPerWave = 1 + dogsPerWave * laneAndSpeedDrawsPerDog;
        // 마지막 충돌을 처리하는 tick에서도 다음 웨이브 하나를 생성한다.
        int scriptedWaves = WAVES_UNTIL_BOTH_PLAYERS_FALL + 1;
        return new Random(0) {
            private int draw;

            @Override
            public int nextInt(int bound) {
                int waveDraw = draw++ - gameSelectionDraws;
                if (waveDraw < 0) return 0;
                if (waveDraw >= scriptedWaves * drawsPerWave) return super.nextInt(bound);
                return switch (waveDraw % drawsPerWave) {
                    case 0, 3 -> 2;
                    case 1 -> 1;
                    default -> 0;
                };
            }
        };
    }

    @Test
    @DisplayName("결과 뒤 로비에 복귀하면 명단 다음에 준비 상태를 보낸다")
    void announcesRosterBeforeReadyState() {
        // given
        List<ServerMsg> remaining = finishDodgeAfterGuestLeaves();

        // when
        dispatcherFixture.dispatcherLoop.tick(RESULT_DISPLAY_END_AFTER_DEPARTURE);

        // then
        assertThat(remaining)
                .startsWith(
                        new ServerMsg.LobbyReturned(List.of(new PlayerInfo(0, "참가자0", 0, 836, 470, Direction.DOWN))),
                        new ServerMsg.ReadyState(0, List.of(0)));
    }

    @Test
    @DisplayName("결과 뒤 로비로 복귀하면 새 참가자가 입장할 수 있다")
    void acceptsNewPlayerAfterReturningToLobby() {
        // given
        finishDodgeAfterGuestLeaves();
        dispatcherFixture.dispatcherLoop.tick(RESULT_DISPLAY_END_AFTER_DEPARTURE);

        // when
        List<ServerMsg> received = dispatcherFixture.joinAt(900, "새참가자", 0, RESULT_DISPLAY_END_AFTER_DEPARTURE + 1);

        // then
        assertThat(received).filteredOn(ServerMsg.Welcome.class::isInstance).hasSize(1);
    }

    private List<ServerMsg> finishDodgeAfterGuestLeaves() {
        dispatcherFixture.startGameAtZero(100, 200);
        dispatcherFixture.sessionManager.leave(200);
        dispatcherFixture.dispatcherLoop.tick(RESULT_TICK_MILLIS);
        List<ServerMsg> remaining = dispatcherFixture.messages(100);
        remaining.clear();
        return remaining;
    }
}
