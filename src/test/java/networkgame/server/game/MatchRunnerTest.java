package networkgame.server.game;

import static networkgame.server.game.MatchRunnerFixture.LOADING_DEADLINE;
import static networkgame.server.game.MatchRunnerFixture.SEND_INTERVAL;
import static networkgame.server.game.MatchRunnerFixture.message;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import networkgame.game.dodge.DodgeMatch;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.PlayerPassengers;
import networkgame.protocol.ServerMsg;
import networkgame.server.session.Outbound;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MatchRunnerTest {
    private final MatchRunnerFixture matchRunnerFixture = new MatchRunnerFixture();

    @Test
    @DisplayName("로딩을 요청하면 전원에게 같은 회차와 경기 종류를 알린다")
    void requestsLoading() {
        // when
        List<Outbound> messages = matchRunnerFixture.load(2);

        // then
        assertThat(messages)
                .containsExactly(new Outbound.Send(
                        matchRunnerFixture.sessions(), new ServerMsg.LoadGame(1, MiniGameType.DODGE)));
    }

    @Test
    @DisplayName("전원 완료 전에는 최소 로딩 시간이 지나도 시작하지 않는다")
    void waitsForAllPlayers() {
        // given
        matchRunnerFixture.load(2);
        matchRunnerFixture.gameManager.completeLoading(100, 1);

        // when
        List<Outbound> messages = matchRunnerFixture.matchRunner.startLoadedGame(0);

        // then
        assertThat(messages).isEmpty();
    }

    @Test
    @DisplayName("전원 완료 후에도 최소 로딩 시간 직전에는 시작하지 않는다")
    void waitsForMinimumLoadingTime() {
        // given
        matchRunnerFixture.completeLoading(2);

        // when
        List<Outbound> messages = matchRunnerFixture.matchRunner.startLoadedGame(-1);

        // then
        assertThat(messages).isEmpty();
    }

    @Test
    @DisplayName("최소 로딩 시간에 도달하면 돌진 피하기 참가자에게 START만 보낸다")
    void startsDodge() {
        // given
        matchRunnerFixture.completeLoading(2);

        // when
        List<Outbound> messages = matchRunnerFixture.matchRunner.startLoadedGame(0);

        // then
        assertThat(messages)
                .containsExactly(new Outbound.Send(
                        matchRunnerFixture.sessions(),
                        new ServerMsg.Start(
                                matchRunnerFixture.gameManager.currentGame().startingPlayers())));
    }

    @Test
    @DisplayName("경기 시작 후에는 START를 다시 보내지 않는다")
    void doesNotRepeatStart() {
        // given
        matchRunnerFixture.start(2);

        // when
        List<Outbound> messages = matchRunnerFixture.matchRunner.startLoadedGame(1);

        // then
        assertThat(messages).isEmpty();
    }

    @Test
    @DisplayName("로딩 제한 시간 직전에는 취소하지 않는다")
    void keepsLoadingBeforeDeadline() {
        // given
        matchRunnerFixture.load(2);

        // when
        List<Outbound> messages = matchRunnerFixture.matchRunner.cancelTimedOutLoading(LOADING_DEADLINE - 1);

        // then
        assertThat(messages).isEmpty();
    }

    @Test
    @DisplayName("로딩 제한 시간에 도달하면 전원에게 취소를 알린다")
    void cancelsAtDeadline() {
        // given
        matchRunnerFixture.load(2);

        // when
        List<Outbound> messages = matchRunnerFixture.matchRunner.cancelTimedOutLoading(LOADING_DEADLINE);

        // then
        assertThat(messages)
                .containsExactly(new Outbound.Send(matchRunnerFixture.sessions(), new ServerMsg.LoadingCancelled(1)));
    }

    @Test
    @DisplayName("취소된 회차에서는 START를 보내지 않는다")
    void doesNotStartCancelledRound() {
        // given
        matchRunnerFixture.load(2);
        matchRunnerFixture.matchRunner.cancelTimedOutLoading(LOADING_DEADLINE);

        // when
        List<Outbound> messages = matchRunnerFixture.matchRunner.startLoadedGame(LOADING_DEADLINE);

        // then
        assertThat(messages).isEmpty();
    }

    @Test
    @DisplayName("시작 직전 명단에서 참가자가 빠지면 남은 참가자에게 로딩 취소를 알린다")
    void cancelsIfMissing() {
        // given
        matchRunnerFixture.completeLoading(2);
        matchRunnerFixture.joinedPlayers.remove(101L);

        // when
        List<Outbound> messages = matchRunnerFixture.matchRunner.startLoadedGame(0);

        // then
        assertThat(messages).containsExactly(Outbound.Send.to(100, new ServerMsg.LoadingCancelled(1)));
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4})
    @DisplayName("열차 참가자 전원에게 START 바로 다음에 승객 배치를 보낸다")
    void sendsTrainPassengersAfterStart(int count) {
        // given
        MatchRunnerFixture train = prepareTrain(count);

        // when
        List<Outbound> messages = train.matchRunner.startLoadedGame(0);

        // then
        assertThat(messages)
                .extracting(MatchRunnerFixture::message)
                .hasExactlyElementsOfTypes(ServerMsg.Start.class, ServerMsg.TrainPassengers.class);
        assertThat(messages)
                .extracting(MatchRunnerFixture::recipients)
                .containsExactly(train.sessions(), train.sessions());
    }

    @Test
    @DisplayName("승객 배치의 참가자 순서는 START와 같다")
    void ordersPassengersByStartOrder() {
        // given
        MatchRunnerFixture train = prepareTrain(3);

        // when
        List<Outbound> messages = train.matchRunner.startLoadedGame(0);

        // then
        ServerMsg.Start start = (ServerMsg.Start) message(messages.getFirst());
        ServerMsg.TrainPassengers passengers = (ServerMsg.TrainPassengers) message(messages.getLast());
        assertThat(passengers.players())
                .extracting(PlayerPassengers::playerId)
                .containsExactlyElementsOf(
                        start.players().stream().map(GamePlayerInfo::id).toList());
    }

    @Test
    @DisplayName("열차 경기의 주기 전송에는 승객 배치를 다시 싣지 않는다")
    void sendsOnlyMovementDuringTrain() {
        // given
        MatchRunnerFixture train = prepareTrain(2);
        train.matchRunner.startLoadedGame(0);

        // when
        List<Outbound> states = train.statesAt(SEND_INTERVAL);

        // then
        assertThat(states)
                .extracting(MatchRunnerFixture::message)
                .hasExactlyElementsOfTypes(ServerMsg.GameMoveState.class);
    }

    private MatchRunnerFixture prepareTrain(int count) {
        MatchRunnerFixture train = new MatchRunnerFixture(FixedIndexRandom.pickingTrain());
        train.completeLoading(count);
        return train;
    }

    @Test
    @DisplayName("로딩 중 퇴장하면 남은 참가자에게 취소를 알린다")
    void cancelsWhenParticipantLeaves() {
        // given
        matchRunnerFixture.load(2);
        matchRunnerFixture.joinedPlayers.remove(101L);

        // when
        List<Outbound> cancelled = matchRunnerFixture.matchRunner.participantLeft(101, 1);

        // then
        assertThat(cancelled).containsExactly(Outbound.Send.to(100, new ServerMsg.LoadingCancelled(1)));
    }

    @Test
    @DisplayName("로딩 중 퇴장자는 시작 명단에서 제외한다")
    void removesPlayerBeforeStart() {
        // given
        matchRunnerFixture.load(2);
        DodgeMatch dodge = (DodgeMatch) matchRunnerFixture.gameManager.currentGame();
        matchRunnerFixture.joinedPlayers.remove(101L);

        // when
        matchRunnerFixture.matchRunner.participantLeft(101, 1);

        // then
        assertThat(dodge.startingPlayers()).extracting(GamePlayerInfo::id).containsExactly(0);
    }

    @Test
    @DisplayName("로딩 중 퇴장은 탈락으로 기록하지 않는다")
    void ignoresDepartureBeforePlayForStandings() {
        // given
        matchRunnerFixture.load(2);
        DodgeMatch dodge = (DodgeMatch) matchRunnerFixture.gameManager.currentGame();
        matchRunnerFixture.joinedPlayers.remove(101L);

        // when
        matchRunnerFixture.matchRunner.participantLeft(101, 1);

        // then
        assertThat(dodge.eliminationTimes()).isEmpty();
    }
}
