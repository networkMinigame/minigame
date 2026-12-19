package networkgame.server.game;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import networkgame.protocol.LoadingTiming;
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
    @DisplayName("전원 준비 후 최소 로딩 시간이 되면 경기 진행 단계가 된다")
    void startsAtMinimumLoadingTime() {
        // given
        GameProgress progress = new GameProgress();
        LoadingRound round = progress.startLoadingFromLobby(List.of(10L, 20L), 0L);
        progress.markReady(10L, round.getLoadingId());
        progress.markReady(20L, round.getLoadingId());

        // when
        boolean started = progress.startIfLoaded(2_000L);

        // then
        assertThat(started).isTrue();
        assertThat(progress.phase()).isEqualTo(GamePhase.PLAYING);
    }

    @Test
    @DisplayName("전원 준비해도 최소 로딩 시간 전에는 시작하지 않는다")
    void waitsForMinimumLoadingTime() {
        // given
        GameProgress progress = new GameProgress();
        LoadingRound round = progress.startLoadingFromLobby(List.of(10L, 20L), 0L);
        progress.markReady(10L, round.getLoadingId());
        progress.markReady(20L, round.getLoadingId());

        // when
        boolean started = progress.startIfLoaded(1_999L);

        // then
        assertThat(started).isFalse();
        assertThat(progress.phase()).isEqualTo(GamePhase.LOADING);
    }

    @Test
    @DisplayName("최소 로딩 시간이 지나도 일부만 준비했으면 시작하지 않는다")
    void waitsForAllParticipants() {
        // given
        GameProgress progress = new GameProgress();
        LoadingRound round = progress.startLoadingFromLobby(List.of(10L, 20L), 0L);
        progress.markReady(10L, round.getLoadingId());

        // when
        boolean started = progress.startIfLoaded(2_000L);

        // then
        assertThat(started).isFalse();
        assertThat(progress.phase()).isEqualTo(GamePhase.LOADING);
    }

    @Test
    @DisplayName("경기 시작 후에는 다시 시작하지 않는다")
    void startsOnlyOnce() {
        // given
        GameProgress progress = new GameProgress();
        LoadingRound round = progress.startLoadingFromLobby(List.of(10L), 0L);
        progress.markReady(10L, round.getLoadingId());
        progress.startIfLoaded(2_000L);

        // when
        boolean started = progress.startIfLoaded(2_033L);

        // then
        assertThat(started).isFalse();
    }

    @Test
    @DisplayName("로딩을 마친 뒤 입장자 목록에서 참가자가 빠졌으면 로비로 돌아간다")
    void cancelsWhenParticipantMissingBeforeStart() {
        // given
        GameProgress progress = new GameProgress();
        LoadingRound round = progress.startLoadingFromLobby(List.of(10L, 20L), 0L);
        progress.markReady(10L, round.getLoadingId());
        progress.markReady(20L, round.getLoadingId());

        // when
        LoadingRound cancelledRound = progress.cancelLoadingIfParticipantMissing(2_000L, List.of(10L));

        // then
        assertThat(cancelledRound).isSameAs(round);
        assertThat(progress.phase()).isEqualTo(GamePhase.LOBBY);
    }

    @Test
    @DisplayName("로딩을 마치기 전에는 참가자가 빠졌는지 확인하지 않는다")
    void skipsParticipantCheckBeforeLoadingDone() {
        // given
        GameProgress progress = new GameProgress();
        LoadingRound round = progress.startLoadingFromLobby(List.of(10L, 20L), 0L);
        progress.markReady(10L, round.getLoadingId());
        progress.markReady(20L, round.getLoadingId());

        // when
        LoadingRound cancelledRound = progress.cancelLoadingIfParticipantMissing(1_999L, List.of(10L));

        // then
        assertThat(cancelledRound).isNull();
        assertThat(progress.phase()).isEqualTo(GamePhase.LOADING);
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
        progress.markReady(10L, round.getLoadingId());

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
        progress.markReady(10L, round.getLoadingId());
        progress.startIfLoaded(2_000L);

        // when
        LoadingRound cancelledRound = progress.cancelLoadingIfParticipantLeft(10L);

        // then
        assertThat(cancelledRound).isNull();
        assertThat(progress.phase()).isEqualTo(GamePhase.PLAYING);
    }

    @Test
    @DisplayName("로딩 시간 제한을 넘으면 로비로 돌아간다")
    void returnsToLobbyAtLoadingTimeout() {
        // given
        GameProgress progress = new GameProgress();
        LoadingRound round = progress.startLoadingFromLobby(List.of(10L, 20L), 0L);

        // when
        LoadingRound cancelledRound = progress.cancelLoadingIfTimedOut(LoadingTiming.LOADING_TIMEOUT_MILLIS);

        // then
        assertThat(cancelledRound).isSameAs(round);
        assertThat(progress.phase()).isEqualTo(GamePhase.LOBBY);
    }

    @Test
    @DisplayName("경기 시작 후에는 로딩 시간 제한을 넘겨도 취소하지 않는다")
    void keepsPlayingAfterLoadingTimeout() {
        // given
        GameProgress progress = new GameProgress();
        LoadingRound round = progress.startLoadingFromLobby(List.of(10L), 0L);
        progress.markReady(10L, round.getLoadingId());
        progress.startIfLoaded(2_000L);

        // when
        LoadingRound cancelledRound = progress.cancelLoadingIfTimedOut(LoadingTiming.LOADING_TIMEOUT_MILLIS);

        // then
        assertThat(cancelledRound).isNull();
        assertThat(progress.phase()).isEqualTo(GamePhase.PLAYING);
    }
}
