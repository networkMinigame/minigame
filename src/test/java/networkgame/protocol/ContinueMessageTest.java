package networkgame.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ContinueMessageTest {
    @Test
    @DisplayName("진행 동의 요청에는 회차와 응답 제한 시간이 담긴다")
    void roundTripsRequest() {
        // given
        var request = new ServerMsg.ContinueRequest(21, 15);

        // when
        String json = MessageCodec.encode(request);

        // then
        assertThat(json).contains("CONTINUE_REQUEST");
        assertThat(MessageCodec.decodeServer(json)).isEqualTo(request);
    }

    @Test
    @DisplayName("진행 동의 응답에는 세션에서 알 수 있는 참가자 ID를 싣지 않는다")
    void roundTripsVote() {
        // given
        var vote = new ClientMsg.ContinueVote(21, false);

        // when
        String json = MessageCodec.encode(vote);

        // then
        assertThat(json).contains("CONTINUE_VOTE").doesNotContain("playerId", "sessionId");
        assertThat(MessageCodec.decodeClient(json)).isEqualTo(vote);
    }
}
