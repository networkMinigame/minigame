package networkgame.server.game;

import static networkgame.server.game.MatchRunnerFixture.message;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.ServerMsg;
import networkgame.server.session.Outbound;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ContinueAfterLeaveTest {
    private static final long END = 10_000;
    private static final long ASK = END + 5_000;
    private static final ClientMsg.ContinueVote YES = new ClientMsg.ContinueVote(1, true);
    private final MatchRunnerFixture fixture = new MatchRunnerFixture(FixedIndexRandom.pickingTrain());

    @Test
    @DisplayName("경기 중 한 명이 나가면 결과 표시 후 남은 두 명에게 한 번만 묻는다")
    void asksRemainingPlayersOnce() {
        // given
        finishAfterDeparture();

        // when
        var early = advance(ASK - 1);
        var request = advance(ASK);
        var repeated = advance(ASK + 1);

        // then
        assertThat(early).isEmpty();
        assertThat(request)
                .containsExactly(new Outbound.Send(List.of(100L, 101L), new ServerMsg.ContinueRequest(1, 15)));
        assertThat(repeated).isEmpty();
    }

    @Test
    @DisplayName("요청 전 응답은 무시하고 남은 전원이 동의한 뒤 다음 경기를 한 번 시작한다")
    void waitsForBothVotes() {
        // given
        finishAfterDeparture();
        fixture.manager.voteToContinue(100, YES);
        advance(ASK);
        fixture.manager.voteToContinue(101, YES);

        // when
        var pending = advance(ASK + 1);
        fixture.manager.voteToContinue(100, YES);
        var next = advance(ASK + 2);

        // then
        assertThat(pending).isEmpty();
        assertThat(next)
                .containsExactly(new Outbound.Send(List.of(100L, 101L), new ServerMsg.LoadGame(2, MiniGameType.DODGE)));
        assertThat(advance(ASK + 3)).isEmpty();
    }

    @Test
    @DisplayName("결과 표시 중 퇴장해도 다음 경기 진행을 묻는다")
    void asksAfterDepartureDuringResults() {
        // given
        fixture.start(3);
        finishTrain();
        leave(102);

        // when
        var messages = advance(ASK);

        // then
        assertThat(message(messages.getFirst())).isInstanceOf(ServerMsg.ContinueRequest.class);
    }

    @Test
    @DisplayName("한 명이라도 거절하면 남은 참가자 명단으로 로비에 복귀한다")
    void returnsOnDecline() {
        // given
        finishAfterDeparture();
        advance(ASK);

        // when
        fixture.manager.voteToContinue(101, new ClientMsg.ContinueVote(1, false));
        var returned = advance(ASK + 1);

        // then
        assertThat(message(returned.getFirst()))
                .isEqualTo(new ServerMsg.LobbyReturned(List.copyOf(fixture.joined.values())));
        assertThat(fixture.manager.phase()).isEqualTo(GamePhase.LOBBY);
    }

    @Test
    @DisplayName("응답이 없으면 15초 뒤 로비로 복귀한다")
    void returnsOnTimeout() {
        // given
        finishAfterDeparture();
        advance(ASK);

        // when
        var returned = advance(ASK + 15_000);

        // then
        assertThat(message(returned.getFirst())).isInstanceOf(ServerMsg.LobbyReturned.class);
    }

    @Test
    @DisplayName("동의 대기 중 전원이 나가면 즉시 다음 입장을 허용한다")
    void resetsWhenEmpty() {
        // given
        finishAfterDeparture();
        advance(ASK);
        leave(100);
        leave(101);

        // when
        fixture.match.finishIfReady(ASK + 1);

        // then
        assertThat(fixture.manager.phase()).isEqualTo(GamePhase.LOBBY);
        assertThat(advance(ASK + 2)).isEmpty();
    }

    private void finishAfterDeparture() {
        fixture.start(3);
        leave(102);
        finishTrain();
    }

    private void leave(long sessionId) {
        int playerId = fixture.joined.remove(sessionId).id();
        fixture.match.participantLeft(sessionId, playerId);
    }

    private void finishTrain() {
        fixture.match.updateCurrentGame(END);
        fixture.match.finishIfReady(END);
    }

    private List<Outbound> advance(long nowMillis) {
        return fixture.match.advanceAfterResultIfDue(nowMillis);
    }
}
