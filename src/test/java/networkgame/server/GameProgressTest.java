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
        LoadingRound round = progress.startLoadingFromLobby(List.of(10L, 20L));

        // then
        assertThat(round).isNotNull();
        assertThat(progress.phase()).isEqualTo(GamePhase.LOADING);
    }

    @Test
    @DisplayName("로딩 중에는 로딩을 다시 시작하지 않는다")
    void ignoresRepeatedLoading() {
        // given
        GameProgress progress = new GameProgress();
        progress.startLoadingFromLobby(List.of(10L));

        // when
        LoadingRound round = progress.startLoadingFromLobby(List.of(10L));

        // then
        assertThat(round).isNull();
    }

    @Test
    @DisplayName("마지막 참가자가 준비하면 경기 진행 단계가 된다")
    void startsWhenLastParticipantReady() {
        // given
        GameProgress progress = new GameProgress();
        LoadingRound round = progress.startLoadingFromLobby(List.of(10L, 20L));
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
        LoadingRound round = progress.startLoadingFromLobby(List.of(10L));
        progress.markReadyAndStartIfAllReady(10L, round.getLoadingId());

        // when
        boolean started = progress.markReadyAndStartIfAllReady(10L, round.getLoadingId());

        // then
        assertThat(started).isFalse();
    }
}
