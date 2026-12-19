package networkgame.server.game;

import static networkgame.game.train.carriage.TrainCarriage.TIME_LIMIT_MILLIS;
import static networkgame.server.game.MatchRunnerFixture.SEND_INTERVAL;
import static networkgame.server.game.MatchRunnerFixture.message;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import networkgame.game.dodge.DodgeMatch;
import networkgame.protocol.LoadingTiming;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.ServerMsg;
import networkgame.server.session.Outbound;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MatchRunnerResultTest {
    private final MatchRunnerFixture matchRunnerFixture = new MatchRunnerFixture();
    private static final long RESULT_TICK = SEND_INTERVAL;
    private static final long RESULT_DISPLAY_MILLIS = 5_000;
    private static final long RETURN_TICK = RESULT_TICK + RESULT_DISPLAY_MILLIS;

    @Test
    @DisplayName("두 명이 생존하면 60초가 지나도 결과를 보내지 않는다")
    void keepsPlayingWithTwoSurvivors() {
        // given
        matchRunnerFixture.start(2);
        long afterOneMinute = 61_000;
        matchRunnerFixture.matchRunner.updateCurrentGame(afterOneMinute);

        // when
        List<Outbound> result = matchRunnerFixture.matchRunner.finishIfReady(afterOneMinute);

        // then
        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("한 명이 남으면 최종 이동 상태 다음에 결과를 보낸다")
    void sendsFinalStateThenResult() {
        // given
        leaveOneSurvivor();

        // when
        List<Outbound> finished = matchRunnerFixture.matchRunner.finishIfReady(RESULT_TICK);

        // then
        assertThat(finished)
                .extracting(MatchRunnerFixture::message)
                .hasExactlyElementsOfTypes(ServerMsg.GameMoveState.class, ServerMsg.GameResult.class);
        assertThat(finished).extracting(MatchRunnerFixture::recipients).containsExactly(List.of(100L), List.of(100L));
    }

    @Test
    @DisplayName("결과에는 모델에서 확정한 순위가 담긴다")
    void reportsFinalStandings() {
        // given
        leaveOneSurvivor();

        // when
        List<Outbound> finished = matchRunnerFixture.matchRunner.finishIfReady(RESULT_TICK);

        // then
        DodgeMatch dodge = (DodgeMatch) matchRunnerFixture.gameManager.currentGame();
        assertThat(message(finished.getLast()))
                .isEqualTo(new ServerMsg.GameResult(MiniGameType.DODGE, dodge.standings()));
    }

    @Test
    @DisplayName("종료 후 결과를 다시 보내지 않는다")
    void doesNotRepeatResult() {
        // given
        finishWithOnePlayer();

        // when
        List<Outbound> repeated = matchRunnerFixture.matchRunner.finishIfReady(RESULT_TICK + 1);

        // then
        assertThat(repeated).isEmpty();
    }

    @Test
    @DisplayName("결과 표시 중에는 경기 상태를 보내지 않는다")
    void stopsPeriodicMessages() {
        // given
        finishWithOnePlayer();

        // when
        List<Outbound> states = matchRunnerFixture.statesAt(RESULT_TICK + SEND_INTERVAL);

        // then
        assertThat(states).isEmpty();
    }

    @Test
    @DisplayName("결과 표시가 끝나기 전에는 로비로 돌아가지 않는다")
    void waitsBeforeReturning() {
        // given
        finishWithOnePlayer();

        // when
        List<Outbound> messages = matchRunnerFixture.matchRunner.advanceAfterResultIfDue(RETURN_TICK - 1);

        // then
        assertThat(messages).isEmpty();
    }

    @Test
    @DisplayName("다음 경기를 시작할 수 없으면 남은 명단을 보내 로비로 복귀한다")
    void returnsToLobby() {
        // given
        finishWithOnePlayer();

        // when
        List<Outbound> returned = matchRunnerFixture.matchRunner.advanceAfterResultIfDue(RETURN_TICK);

        // then
        assertThat(returned)
                .containsExactly(Outbound.Send.to(
                        100, new ServerMsg.LobbyReturned(List.of(matchRunnerFixture.joinedPlayers.get(100L)))));
    }

    @Test
    @DisplayName("로비 복귀 알림을 반복하지 않는다")
    void doesNotRepeatReturn() {
        // given
        finishWithOnePlayer();
        matchRunnerFixture.matchRunner.advanceAfterResultIfDue(RETURN_TICK);

        // when
        List<Outbound> messages = matchRunnerFixture.matchRunner.advanceAfterResultIfDue(RETURN_TICK + 1);

        // then
        assertThat(messages).isEmpty();
    }

    @Test
    @DisplayName("결과 표시가 끝나기 전에는 다음 경기를 로딩하지 않는다")
    void waitsBeforeLoadingNextGame() {
        // given
        long nextAt = finishWithTwoConnectedPlayers() + RESULT_DISPLAY_MILLIS;

        // when
        List<Outbound> next = matchRunnerFixture.matchRunner.advanceAfterResultIfDue(nextAt - 1);

        // then
        assertThat(next).isEmpty();
    }

    @Test
    @DisplayName("결과 표시가 끝나면 아직 진행하지 않은 열차 경기를 로딩한다")
    void loadsTrain() {
        // given
        long nextAt = finishWithTwoConnectedPlayers() + RESULT_DISPLAY_MILLIS;

        // when
        List<Outbound> next = matchRunnerFixture.matchRunner.advanceAfterResultIfDue(nextAt);

        // then
        assertThat(next)
                .containsExactly(new Outbound.Send(
                        matchRunnerFixture.sessions(), new ServerMsg.LoadGame(2, MiniGameType.TRAIN)));
    }

    @Test
    @DisplayName("다음 경기의 로딩 요청을 반복하지 않는다")
    void loadsOnlyOnce() {
        // given
        long loadedAt = loadNextGame();

        // when
        List<Outbound> next = matchRunnerFixture.matchRunner.advanceAfterResultIfDue(loadedAt + 1);

        // then
        assertThat(next).isEmpty();
    }

    @Test
    @DisplayName("다음 경기에서도 마지막 로딩 완료를 기다린다")
    void waitsForLastParticipant() {
        // given
        long loadedAt = loadNextGame();
        matchRunnerFixture.gameManager.completeLoading(100, 2);

        // when
        List<Outbound> messages =
                matchRunnerFixture.matchRunner.startLoadedGame(loadedAt + LoadingTiming.MIN_LOADING_MILLIS);

        // then
        assertThat(messages).isEmpty();
    }

    @Test
    @DisplayName("다음 경기의 로딩을 모두 마치면 시작한다")
    void startsNextGame() {
        // given
        long loadedAt = loadNextGame();
        matchRunnerFixture.sessions().forEach(id -> matchRunnerFixture.gameManager.completeLoading(id, 2));

        // when
        List<Outbound> messages =
                matchRunnerFixture.matchRunner.startLoadedGame(loadedAt + LoadingTiming.MIN_LOADING_MILLIS);

        // then
        assertThat(message(messages.getFirst())).isInstanceOf(ServerMsg.Start.class);
    }

    @Test
    @DisplayName("두 경기를 다 끝내면 두 참가자가 남아도 로비로 돌아간다")
    void returnsToLobbyAfterBothGames() {
        // given
        long trainLoadedAt = loadNextGame();
        long trainStartedAt = trainLoadedAt + LoadingTiming.MIN_LOADING_MILLIS;
        long trainEndedAt = trainStartedAt + TIME_LIMIT_MILLIS;
        MatchRunner runner = matchRunnerFixture.matchRunner;
        matchRunnerFixture.sessions().forEach(id -> matchRunnerFixture.gameManager.completeLoading(id, 2));
        runner.startLoadedGame(trainStartedAt);
        runner.updateCurrentGame(trainEndedAt);
        ServerMsg.GameResult result = (ServerMsg.GameResult)
                message(runner.finishIfReady(trainEndedAt).getLast());
        assertThat(result.gameType()).isEqualTo(MiniGameType.TRAIN);
        Outbound expected = new Outbound.Send(
                matchRunnerFixture.sessions(),
                new ServerMsg.LobbyReturned(List.copyOf(matchRunnerFixture.joinedPlayers.values())));

        // when
        List<Outbound> returned = runner.advanceAfterResultIfDue(trainEndedAt + RESULT_DISPLAY_MILLIS);

        // then
        assertThat(returned).containsExactly(expected);
        assertThat(matchRunnerFixture.gameManager.phase()).isEqualTo(GamePhase.LOBBY);
    }

    private void leaveOneSurvivor() {
        matchRunnerFixture.start(2);
        matchRunnerFixture.matchRunner.updateCurrentGame(RESULT_TICK);
        matchRunnerFixture.joinedPlayers.remove(101L);
        matchRunnerFixture.matchRunner.participantLeft(101, 1);
    }

    private void finishWithOnePlayer() {
        leaveOneSurvivor();
        matchRunnerFixture.matchRunner.finishIfReady(RESULT_TICK);
    }

    // 다음 경기에는 두 연결이 필요하므로 퇴장 대신 실제 충돌로 경기를 끝낸다.
    private long finishWithTwoConnectedPlayers() {
        matchRunnerFixture.start(2);
        long simulationLimitMillis = 120_000;
        for (long now = SEND_INTERVAL; now <= simulationLimitMillis; now += SEND_INTERVAL) {
            matchRunnerFixture.matchRunner.updateCurrentGame(now);
            if (!matchRunnerFixture.matchRunner.finishIfReady(now).isEmpty()) {
                return now;
            }
        }
        throw new AssertionError("두 참가자가 정지한 경기에서 종료에 도달하지 못했습니다.");
    }

    private long loadNextGame() {
        long loadAt = finishWithTwoConnectedPlayers() + RESULT_DISPLAY_MILLIS;
        matchRunnerFixture.matchRunner.advanceAfterResultIfDue(loadAt);
        return loadAt;
    }
}
