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
    void returnsToLobbyWhenParticipantLeaves() {
        // given
        GameProgress progress = new GameProgress();
        LoadingRound round = progress.startLoadingFromLobby(List.of(10L, 20L), 0L);

        // when
        LoadingRound cancelledRound = progress.cancelLoadingIfParticipantLeft(10L);

        // then
        assertThat(cancelledRound).isSameAs(round);
        assertThat(progress.phase()).isEqualTo(GamePhase.LOBBY);
    }

    @Test
    @DisplayName("준비를 마친 참가자가 나가도 로비로 돌아간다")
    void returnsToLobbyWhenReadyParticipantLeaves() {
        // given
        GameProgress progress = new GameProgress();
        LoadingRound round = progress.startLoadingFromLobby(List.of(10L, 20L), 0L);
        progress.markReadyAndStartIfAllReady(10L, round.getLoadingId());

        // when
        progress.cancelLoadingIfParticipantLeft(10L);

        // then
        assertThat(progress.phase()).isEqualTo(GamePhase.LOBBY);
    }

    @Test
    @DisplayName("경기 시작 후 참가자가 나가면 취소하지 않는다")
    void keepsPlayingWhenParticipantLeavesAfterStart() {
        // given
        GameProgress progress = new GameProgress();
        LoadingRound round = progress.startLoadingFromLobby(List.of(10L), 0L);
        progress.markReadyAndStartIfAllReady(10L, round.getLoadingId());

        // when
        LoadingRound cancelledRound = progress.cancelLoadingIfParticipantLeft(10L);

        // then
        assertThat(cancelledRound).isNull();
        assertThat(progress.phase()).isEqualTo(GamePhase.PLAYING);
    }

    @Test
    @DisplayName("로딩 시작 후 10초가 지나면 로비로 돌아간다")
    void returnsToLobbyAtLoadingTimeout() {
        // given
        GameProgress progress = new GameProgress();
        LoadingRound round = progress.startLoadingFromLobby(List.of(10L, 20L), 0L);

        // when
        LoadingRound cancelledRound = progress.cancelLoadingIfTimedOut(10_000L);

        // then
        assertThat(cancelledRound).isSameAs(round);
        assertThat(progress.phase()).isEqualTo(GamePhase.LOBBY);
    }

    @Test
    @DisplayName("경기 시작 후에는 10초가 지나도 취소하지 않는다")
    void keepsPlayingAfterLoadingTimeout() {
        // given
        GameProgress progress = new GameProgress();
        LoadingRound round = progress.startLoadingFromLobby(List.of(10L), 0L);
        progress.markReadyAndStartIfAllReady(10L, round.getLoadingId());

        // when
        LoadingRound cancelledRound = progress.cancelLoadingIfTimedOut(10_000L);

        // then
        assertThat(cancelledRound).isNull();
        assertThat(progress.phase()).isEqualTo(GamePhase.PLAYING);
    }
}
