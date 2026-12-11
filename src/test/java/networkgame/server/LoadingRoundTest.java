package networkgame.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LoadingRoundTest {
    @Test
    @DisplayName("일부 참가자만 준비하면 전원 준비가 아니다")
    void partialReady() {
        // given
        LoadingRound round = new LoadingRound(1L, List.of(10L, 20L));

        // when
        boolean allReady = round.markReadyAndCheckAllReady(10L, 1L);

        // then
        assertThat(allReady).isFalse();
    }

    @Test
    @DisplayName("마지막 참가자가 준비하면 전원 준비다")
    void lastReady() {
        // given
        LoadingRound round = new LoadingRound(1L, List.of(10L, 20L));
        round.markReadyAndCheckAllReady(10L, 1L);

        // when
        boolean allReady = round.markReadyAndCheckAllReady(20L, 1L);

        // then
        assertThat(allReady).isTrue();
    }

    @Test
    @DisplayName("이미 준비한 참가자가 다시 준비해도 전원 준비로 판정하지 않는다")
    void duplicateReady() {
        // given
        LoadingRound round = new LoadingRound(1L, List.of(10L));
        round.markReadyAndCheckAllReady(10L, 1L);

        // when
        boolean allReady = round.markReadyAndCheckAllReady(10L, 1L);

        // then
        assertThat(allReady).isFalse();
    }

    @Test
    @DisplayName("다른 회차의 준비 완료는 대기 상태를 바꾸지 않는다")
    void otherRoundReadyIgnored() {
        // given
        LoadingRound round = new LoadingRound(2L, List.of(10L, 20L));
        round.markReadyAndCheckAllReady(10L, 1L);

        // when
        boolean allReady = round.markReadyAndCheckAllReady(20L, 2L);

        // then
        assertThat(allReady).isFalse();
    }

    @Test
    @DisplayName("비참가자의 준비 완료는 전원 준비로 판정하지 않는다")
    void nonParticipantReadyIgnored() {
        // given
        LoadingRound round = new LoadingRound(1L, List.of(10L));

        // when
        boolean allReady = round.markReadyAndCheckAllReady(99L, 1L);

        // then
        assertThat(allReady).isFalse();
    }

    @Test
    @DisplayName("준비한 참가자도 회차 참가자로 남는다")
    void readyParticipantRemains() {
        // given
        LoadingRound round = new LoadingRound(1L, List.of(10L, 20L));
        round.markReadyAndCheckAllReady(10L, 1L);

        // when
        boolean participant = round.hasParticipant(10L);

        // then
        assertThat(participant).isTrue();
    }

    @Test
    @DisplayName("생성 후 호출자가 명단을 바꿔도 회차 참가자는 바뀌지 않는다")
    void participantsCopied() {
        // given
        List<Long> sessionIds = new ArrayList<>(List.of(10L));
        LoadingRound round = new LoadingRound(1L, sessionIds);
        sessionIds.add(20L);

        // when
        boolean participant = round.hasParticipant(20L);

        // then
        assertThat(participant).isFalse();
    }

    @Test
    @DisplayName("참가자가 없으면 회차를 만들 수 없다")
    void emptyParticipantsRejected() {
        // given
        List<Long> sessionIds = List.of();

        // when
        ThrowingCallable creation = () -> new LoadingRound(1L, sessionIds);

        // then
        assertThatThrownBy(creation).isInstanceOf(IllegalArgumentException.class);
    }
}
