package networkgame.server.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import networkgame.protocol.LoadingTiming;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LoadingRoundTest {
    @Test
    @DisplayName("일부 참가자만 준비하면 전원 준비가 아니다")
    void partialReady() {
        // given
        LoadingRound round = new LoadingRound(1L, List.of(10L, 20L), 0L);

        // when
        round.markReady(10L, 1L);

        // then
        assertThat(round.isAllReady()).isFalse();
    }

    @Test
    @DisplayName("마지막 참가자가 준비하면 전원 준비다")
    void lastReady() {
        // given
        LoadingRound round = new LoadingRound(1L, List.of(10L, 20L), 0L);
        round.markReady(10L, 1L);

        // when
        round.markReady(20L, 1L);

        // then
        assertThat(round.isAllReady()).isTrue();
    }

    @Test
    @DisplayName("이미 준비한 참가자가 다시 준비해도 남은 참가자를 준비로 치지 않는다")
    void duplicateReady() {
        // given
        LoadingRound round = new LoadingRound(1L, List.of(10L, 20L), 0L);
        round.markReady(10L, 1L);

        // when
        round.markReady(10L, 1L);

        // then
        assertThat(round.isAllReady()).isFalse();
    }

    @Test
    @DisplayName("다른 회차의 준비 완료는 대기 상태를 바꾸지 않는다")
    void otherRoundReadyIgnored() {
        // given
        LoadingRound round = new LoadingRound(2L, List.of(10L, 20L), 0L);
        round.markReady(10L, 1L);

        // when
        round.markReady(20L, 2L);

        // then
        assertThat(round.isAllReady()).isFalse();
    }

    @Test
    @DisplayName("비참가자의 준비 완료는 전원 준비로 판정하지 않는다")
    void nonParticipantReadyIgnored() {
        // given
        LoadingRound round = new LoadingRound(1L, List.of(10L), 0L);

        // when
        round.markReady(99L, 1L);

        // then
        assertThat(round.isAllReady()).isFalse();
    }

    @Test
    @DisplayName("명단에 없는 세션은 참가자가 아니다")
    void nonParticipant() {
        // given
        LoadingRound round = new LoadingRound(1L, List.of(10L), 0L);

        // when
        boolean participant = round.hasParticipant(99L);

        // then
        assertThat(participant).isFalse();
    }

    @Test
    @DisplayName("로딩 시작 후 9,999ms에는 시간 초과가 아니다")
    void notTimedOutBeforeTenSeconds() {
        // given
        LoadingRound round = new LoadingRound(1L, List.of(10L), 0L);

        // when
        boolean timedOut = round.hasTimedOut(LoadingTiming.LOADING_TIMEOUT_MILLIS - 1);

        // then
        assertThat(timedOut).isFalse();
    }

    @Test
    @DisplayName("로딩 시작 후 10,000ms에는 시간 초과다")
    void timedOutAtTenSeconds() {
        // given
        LoadingRound round = new LoadingRound(1L, List.of(10L), 0L);

        // when
        boolean timedOut = round.hasTimedOut(LoadingTiming.LOADING_TIMEOUT_MILLIS);

        // then
        assertThat(timedOut).isTrue();
    }

    @Test
    @DisplayName("로딩 시작 후 1,999ms에는 최소 로딩 시간이 지나지 않았다")
    void minimumDurationNotReached() {
        // given
        LoadingRound round = new LoadingRound(1L, List.of(10L), 0L);

        // when
        boolean reached = round.hasReachedMinimumDuration(1_999L);

        // then
        assertThat(reached).isFalse();
    }

    @Test
    @DisplayName("로딩 시작 후 2,000ms에는 최소 로딩 시간이 지났다")
    void minimumDurationReached() {
        // given
        LoadingRound round = new LoadingRound(1L, List.of(10L), 0L);

        // when
        boolean reached = round.hasReachedMinimumDuration(2_000L);

        // then
        assertThat(reached).isTrue();
    }

    @Test
    @DisplayName("입장자 목록에 참가자가 모두 있으면 전원 입장 중이다")
    void allParticipantsJoined() {
        // given
        LoadingRound round = new LoadingRound(1L, List.of(10L, 20L), 0L);

        // when
        boolean allJoined = round.hasAllParticipantsIn(List.of(10L, 20L, 30L));

        // then
        assertThat(allJoined).isTrue();
    }

    @Test
    @DisplayName("입장자 목록에서 참가자가 한 명이라도 빠지면 전원 입장 중이 아니다")
    void participantMissing() {
        // given
        LoadingRound round = new LoadingRound(1L, List.of(10L, 20L), 0L);

        // when
        boolean allJoined = round.hasAllParticipantsIn(List.of(10L));

        // then
        assertThat(allJoined).isFalse();
    }

    @Test
    @DisplayName("생성 후 호출자가 명단을 바꿔도 회차 참가자는 바뀌지 않는다")
    void participantsCopied() {
        // given
        List<Long> sessionIds = new ArrayList<>(List.of(10L));
        LoadingRound round = new LoadingRound(1L, sessionIds, 0L);
        sessionIds.add(20L);

        // when
        List<Long> participantSessionIds = round.getParticipantSessionIds();

        // then
        assertThat(participantSessionIds).containsExactly(10L);
    }

    @Test
    @DisplayName("참가자가 없으면 회차를 만들 수 없다")
    void emptyParticipantsRejected() {
        // given
        List<Long> sessionIds = List.of();

        // when
        ThrowingCallable creation = () -> new LoadingRound(1L, sessionIds, 0L);

        // then
        assertThatThrownBy(creation).isInstanceOf(IllegalArgumentException.class);
    }
}
