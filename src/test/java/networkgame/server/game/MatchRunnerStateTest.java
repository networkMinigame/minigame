package networkgame.server.game;

import static networkgame.server.game.MatchRunnerFixture.LOADING_DEADLINE;
import static networkgame.server.game.MatchRunnerFixture.SEND_INTERVAL;
import static networkgame.server.game.MatchRunnerFixture.message;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import networkgame.protocol.DogState;
import networkgame.protocol.GamePlayerState;
import networkgame.protocol.ServerMsg;
import networkgame.server.session.Outbound;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class MatchRunnerStateTest {
    private final MatchRunnerFixture fixture = new MatchRunnerFixture();
    private static final long DELAYED_TICK = 6_000;

    @Test
    @DisplayName("로비에는 경기 상태를 보내지 않는다")
    void skipsLobby() {
        // when
        List<Outbound> messages = fixture.statesAt(SEND_INTERVAL);

        // then
        assertThat(messages).isEmpty();
    }

    @Test
    @DisplayName("로딩 중에는 경기 상태를 보내지 않는다")
    void skipsLoading() {
        // given
        fixture.load(2);

        // when
        List<Outbound> messages = fixture.statesAt(SEND_INTERVAL);

        // then
        assertThat(messages).isEmpty();
    }

    @Test
    @DisplayName("로딩 취소 후에는 경기 상태를 보내지 않는다")
    void skipsCancelled() {
        // given
        fixture.load(2);
        fixture.match.cancelTimedOutLoading(LOADING_DEADLINE);

        // when
        List<Outbound> messages = fixture.statesAt(LOADING_DEADLINE);

        // then
        assertThat(messages).isEmpty();
    }

    @Test
    @DisplayName("전송 주기 전에는 상태를 보내지 않는다")
    void waitsForFirstInterval() {
        // given
        fixture.start(2);

        // when
        List<Outbound> states = fixture.statesAt(SEND_INTERVAL - 1);

        // then
        assertThat(states).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4})
    @DisplayName("돌진 피하기 참가자 전원에게 이동 상태 다음에 강아지 상태를 보낸다")
    void sendsStatesInOrder(int count) {
        // given
        fixture.start(count);

        // when
        List<Outbound> states = fixture.statesAt(SEND_INTERVAL);

        // then
        assertThat(states)
                .extracting(MatchRunnerFixture::message)
                .hasExactlyElementsOfTypes(ServerMsg.GameMoveState.class, ServerMsg.DogWaveState.class);
        assertThat(states)
                .extracting(MatchRunnerFixture::recipients)
                .containsExactly(fixture.sessions(), fixture.sessions());
    }

    @ParameterizedTest
    @ValueSource(longs = {0, SEND_INTERVAL - 1})
    @DisplayName("같은 시각과 주기 직전에는 다시 보내지 않는다")
    void skipsUntilNextInterval(long elapsedMillis) {
        // given
        fixture.start(2);
        fixture.statesAt(SEND_INTERVAL);

        // when
        List<Outbound> states = fixture.statesAt(SEND_INTERVAL + elapsedMillis);

        // then
        assertThat(states).isEmpty();
    }

    @Test
    @DisplayName("다음 주기에 이동 상태를 다시 보낸다")
    void sendsNextState() {
        // given
        fixture.start(2);
        fixture.statesAt(SEND_INTERVAL);

        // when
        List<Outbound> states = fixture.statesAt(2 * SEND_INTERVAL);

        // then
        assertThat(message(states.getFirst())).isInstanceOf(ServerMsg.GameMoveState.class);
    }

    @Test
    @DisplayName("지연된 주기에 밀린 상태를 몰아서 보내지 않는다")
    void skipsMissedIntervals() {
        // given
        fixture.start(2);

        // when
        List<Outbound> states = fixture.statesAt(DELAYED_TICK);

        // then
        assertThat(states)
                .extracting(MatchRunnerFixture::message)
                .hasExactlyElementsOfTypes(ServerMsg.GameMoveState.class, ServerMsg.DogWaveState.class);
    }

    @Test
    @DisplayName("지연된 전송 직후에는 새 전송 주기를 기다린다")
    void waitsAfterDelay() {
        // given
        fixture.start(2);
        fixture.statesAt(DELAYED_TICK);

        // when
        List<Outbound> states = fixture.statesAt(DELAYED_TICK + SEND_INTERVAL - 1);

        // then
        assertThat(states).isEmpty();
    }

    @Test
    @DisplayName("지연된 전송 시점부터 한 주기가 지나면 다시 보낸다")
    void resumesAfterDelay() {
        // given
        fixture.start(2);
        fixture.statesAt(DELAYED_TICK);

        // when
        List<Outbound> states = fixture.statesAt(DELAYED_TICK + SEND_INTERVAL);

        // then
        assertThat(states).hasSize(2);
    }

    @ParameterizedTest
    @CsvSource({"33, WARNING", "1000, CHARGING", "6000, WARNING"})
    @DisplayName("강아지의 현재 단계를 상태 메시지로 변환한다")
    void reportsDogPhase(long nowMillis, DogState.Phase phase) {
        // given
        fixture.start(2);

        // when
        ServerMsg.DogWaveState wave =
                (ServerMsg.DogWaveState) message(fixture.statesAt(nowMillis).getLast());

        // then
        assertThat(wave.dogs()).isNotEmpty().allMatch(dog -> dog.phase() == phase);
    }

    @Test
    @DisplayName("마지막 강아지가 사라지면 빈 목록을 보낸다")
    void sendsEmptyWave() {
        // given
        fixture.start(2);
        // 가장 느린 강아지가 나가고 다음 웨이브가 시작되기 전이다.
        long betweenWaves = 2_800;

        // when
        List<Outbound> states = fixture.statesAt(betweenWaves);

        // then
        assertThat(states.getLast())
                .isEqualTo(new Outbound.Send(fixture.sessions(), new ServerMsg.DogWaveState(List.of())));
    }

    @ParameterizedTest
    @ValueSource(longs = {1_500, 2_500})
    @DisplayName("지연된 전송은 모델에 있는 최신 목숨과 무적 상태를 그대로 전달한다")
    void reportsCurrentHealth(long nowMillis) {
        // given
        fixture.start(2);
        fixture.match.updateCurrentGame(nowMillis);
        List<GamePlayerState> latest = fixture.manager.playingGame().playerMoveStates();

        // when
        List<Outbound> states = fixture.match.gameStatesIfDue(nowMillis);

        // then
        assertThat(states.getFirst())
                .isEqualTo(new Outbound.Send(fixture.sessions(), new ServerMsg.GameMoveState(latest)));
    }
}
