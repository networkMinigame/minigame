package networkgame.server.game;

import static networkgame.server.game.ContinuePoll.Decision.*;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import networkgame.protocol.ClientMsg;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ContinuePollTest {
    private static final List<Long> VOTERS = List.of(10L, 30L);
    private static final ClientMsg.ContinueVote YES = new ClientMsg.ContinueVote(7, true);
    private static final ClientMsg.ContinueVote NO = new ClientMsg.ContinueVote(7, false);
    private final ContinuePoll poll = new ContinuePoll(7, VOTERS, 500);

    @Test
    @DisplayName("이전 회차와 명단 밖 응답은 투표에 반영하지 않는다")
    void ignoresOtherRoundsAndSessions() {
        // given
        poll.vote(10, YES);

        // when
        poll.vote(30, new ClientMsg.ContinueVote(6, true));
        poll.vote(20, NO);

        // then
        assertThat(poll.decision(VOTERS, 501)).isEqualTo(WAIT);
    }

    @Test
    @DisplayName("한 세션의 반복 동의는 한 표다")
    void countsOnce() {
        // given
        poll.vote(10, YES);

        // when
        poll.vote(10, YES);

        // then
        assertThat(poll.decision(VOTERS, 501)).isEqualTo(WAIT);
    }

    @Test
    @DisplayName("첫 응답만 인정하고 마감 직전 전원 동의하면 진행한다")
    void acceptsFirstResponse() {
        // given
        poll.vote(10, YES);
        poll.vote(10, NO);

        // when
        poll.vote(30, YES);

        // then
        assertThat(poll.decision(VOTERS, 15_499)).isEqualTo(CONTINUE);
    }

    @Test
    @DisplayName("마감 시각에 읽은 마지막 동의는 인정하지 않는다")
    void expiresAtDeadline() {
        // given
        poll.vote(10, YES);
        poll.vote(30, YES);

        // when
        var result = poll.decision(VOTERS, 15_500);

        // then
        assertThat(result).isEqualTo(RETURN_TO_LOBBY);
    }

    @Test
    @DisplayName("마지막 표를 받은 주기에 참가자가 나가면 로비로 돌아간다")
    void cancelsOnDeparture() {
        // given
        poll.vote(10, YES);
        poll.vote(30, YES);

        // when
        var result = poll.decision(List.of(10L), 501);

        // then
        assertThat(result).isEqualTo(RETURN_TO_LOBBY);
    }
}
