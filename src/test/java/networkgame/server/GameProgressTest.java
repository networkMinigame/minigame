package networkgame.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GameProgressTest {
    @Test
    @DisplayName("처음에는 로비 단계이다")
    void beginsInLobby() {
        // given
        GameProgress progress = new GameProgress();

        // when
        GamePhase phase = progress.phase();

        // then
        assertThat(phase).isEqualTo(GamePhase.LOBBY);
    }

    @Test
    @DisplayName("로비에서 로딩을 시작하면 로딩 단계가 된다")
    void startsLoadingFromLobby() {
        // given
        GameProgress progress = new GameProgress();

        // when
        LoadingRound round = progress.startLoadingFromLobby(List.of(10L, 20L), 0L);

        // then
        assertThat(round).isNotNull();
        assertThat(progress.phase()).isEqualTo(GamePhase.LOADING);
    }

    @Test
    @DisplayName("로딩 중에는 로딩을 다시 시작하지 않는다")
    void ignoresRepeatedLoading() {
        // given
        GameProgress progress = new GameProgress();
        progress.startLoadingFromLobby(List.of(10L), 0L);

        // when
        LoadingRound round = progress.startLoadingFromLobby(List.of(10L), 0L);

        // then
        assertThat(round).isNull();
    }

    @Test
    @DisplayName("일부 참가자만 준비하면 로딩 단계에 머문다")
    void staysLoadingUntilAllReady() {
        // given
        GameProgress progress = new GameProgress();
        LoadingRound round = progress.startLoadingFromLobby(List.of(10L, 20L), 0L);

        // when
        boolean started = progress.markReadyAndStartIfAllReady(10L, round.getLoadingId());

        // then
        assertThat(started).isFalse();
        assertThat(progress.phase()).isEqualTo(GamePhase.LOADING);
    }

    @Test
    @DisplayName("마지막 참가자가 준비하면 경기 진행 단계가 된다")
    void startsWhenLastParticipantReady() {
        // given
        GameProgress progress = new GameProgress();
        LoadingRound round = progress.startLoadingFromLobby(List.of(10L, 20L), 0L);
        progress.markReadyAndStartIfAllReady(10L, round.getLoadingId());

        // when
        boolean started = progress.markReadyAndStartIfAllReady(20L, round.getLoadingId());

        // then
        assertThat(started).isTrue();
        assertThat(progress.phase()).isEqualTo(GamePhase.PLAYING);
    }

    @Test
    @DisplayName("경기 시작 후 다시 온 준비 완료로는 다시 시작하지 않는다")
    void ignoresReadyAfterStart() {
        // given
        GameProgress progress = new GameProgress();
        LoadingRound round = progress.startLoadingFromLobby(List.of(10L), 0L);
        progress.markReadyAndStartIfAllReady(10L, round.getLoadingId());

        // when
        boolean started = progress.markReadyAndStartIfAllReady(10L, round.getLoadingId());

        // then
        assertThat(started).isFalse();
    }

    @Test
    @DisplayName("로딩 중 참가자가 나가면 로비로 돌아간다")
    void cancelsLoadingWhenParticipantLeaves() {
        // given
        GameProgress progress = new GameProgress();
        progress.startLoadingFromLobby(List.of(10L, 20L), 0L);

        // when
        boolean cancelled = progress.cancelLoadingIfParticipantLeft(10L);

        // then
        assertThat(cancelled).isTrue();
        assertThat(progress.phase()).isEqualTo(GamePhase.LOBBY);
    }

    @Test
    @DisplayName("준비를 마친 참가자가 나가도 로딩을 취소한다")
    void cancelsLoadingWhenReadyParticipantLeaves() {
        // given
        GameProgress progress = new GameProgress();
        LoadingRound round = progress.startLoadingFromLobby(List.of(10L, 20L), 0L);
        progress.markReadyAndStartIfAllReady(10L, round.getLoadingId());

        // when
        boolean cancelled = progress.cancelLoadingIfParticipantLeft(10L);

        // then
        assertThat(cancelled).isTrue();
    }

    @Test
    @DisplayName("비참가자가 나가면 로딩을 취소하지 않는다")
    void keepsLoadingWhenNonParticipantLeaves() {
        // given
        GameProgress progress = new GameProgress();
        progress.startLoadingFromLobby(List.of(10L), 0L);

        // when
        boolean cancelled = progress.cancelLoadingIfParticipantLeft(99L);

        // then
        assertThat(cancelled).isFalse();
        assertThat(progress.phase()).isEqualTo(GamePhase.LOADING);
    }

    @Test
    @DisplayName("취소 후 새 회차에서는 이전 회차의 준비 완료를 무시한다")
    void ignoresReadyFromCancelledRound() {
        // given
        GameProgress progress = new GameProgress();
        LoadingRound cancelledRound = progress.startLoadingFromLobby(List.of(10L), 0L);
        progress.cancelLoadingIfParticipantLeft(10L);
        progress.startLoadingFromLobby(List.of(20L), 0L);

        // when
        boolean started = progress.markReadyAndStartIfAllReady(20L, cancelledRound.getLoadingId());

        // then
        assertThat(started).isFalse();
        assertThat(progress.phase()).isEqualTo(GamePhase.LOADING);
    }

    @Test
    @DisplayName("로딩 시작 후 10초가 지나기 전에는 취소하지 않는다")
    void keepsLoadingBeforeTimeout() {
        // given
        GameProgress progress = new GameProgress();
        progress.startLoadingFromLobby(List.of(10L), 1_000L);

        // when
        boolean cancelled = progress.cancelLoadingIfTimedOut(10_999L);

        // then
        assertThat(cancelled).isFalse();
        assertThat(progress.phase()).isEqualTo(GamePhase.LOADING);
    }

    @Test
    @DisplayName("로딩 시작 후 10초가 지나면 취소하고 로비로 돌아간다")
    void cancelsLoadingAtTimeout() {
        // given
        GameProgress progress = new GameProgress();
        progress.startLoadingFromLobby(List.of(10L), 1_000L);

        // when
        boolean cancelled = progress.cancelLoadingIfTimedOut(11_000L);

        // then
        assertThat(cancelled).isTrue();
        assertThat(progress.phase()).isEqualTo(GamePhase.LOBBY);
    }

    @Test
    @DisplayName("경기가 시작된 뒤에는 시간이 지나도 취소하지 않는다")
    void keepsPlayingAfterTimeout() {
        // given
        GameProgress progress = new GameProgress();
        LoadingRound round = progress.startLoadingFromLobby(List.of(10L), 0L);
        progress.markReadyAndStartIfAllReady(10L, round.getLoadingId());

        // when
        boolean cancelled = progress.cancelLoadingIfTimedOut(10_000L);

        // then
        assertThat(cancelled).isFalse();
        assertThat(progress.phase()).isEqualTo(GamePhase.PLAYING);
    }
}
