package networkgame.server;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

class GameProgressTest {
    @Test
    @DisplayName("처음에는 로비 단계이다")
    void beginsInLobby() {
        // given
        GameProgress progress = new GameProgress();

        // when
        GamePhase phase = progress.getPhase();

        // then
        assertThat(phase).isEqualTo(GamePhase.LOBBY);
    }

    @Test
    @DisplayName("로비에서 시작하면 경기 진행 단계가 된다")
    void startsFromLobby() {
        // given
        GameProgress progress = new GameProgress();

        // when
        boolean started = progress.startGameFromLobby();

        // then
        assertThat(started).isTrue();
        assertThat(progress.getPhase()).isEqualTo(GamePhase.PLAYING);
    }

    @Test
    @DisplayName("이미 시작한 경기는 다시 시작하지 않는다")
    void ignoresRepeatedStart() {
        // given
        GameProgress progress = new GameProgress();
        progress.startGameFromLobby();

        // when
        boolean started = progress.startGameFromLobby();

        // then
        assertThat(started).isFalse();
        assertThat(progress.getPhase()).isEqualTo(GamePhase.PLAYING);
    }

    @Test
    @DisplayName("참가자들의 화면 준비를 기다리기 시작한다")
    void beginsLoadingFromLobby() {
        // given
        GameProgress gameProgress = new GameProgress();
        List<Long> participants = List.of(10L, 20L);

        // when
        boolean began = gameProgress.tryBeginLoading(participants);

        // then
        assertThat(began).isTrue();
        assertThat(gameProgress.getPhase()).isEqualTo(GamePhase.LOADING);
    }

    @Test
    @DisplayName("한 참가자가 준비 완료를 반복해도 다른 참가자를 기다린다")
    void waitsForOtherParticipantAfterRepeatedCompletion() {
        // given
        GameProgress gameProgress = new GameProgress();
        gameProgress.tryBeginLoading(List.of(10L, 20L));
        gameProgress.recordLoadCompletion(10L);

        // when
        boolean started = gameProgress.recordLoadCompletion(10L);

        // then
        assertThat(started).isFalse();
        assertThat(gameProgress.getPhase()).isEqualTo(GamePhase.LOADING);
    }

    @Test
    @DisplayName("마지막 참가자가 준비를 마치면 경기를 시작한다")
    void startsWhenLastParticipantCompletesLoading() {
        // given
        GameProgress gameProgress = new GameProgress();
        gameProgress.tryBeginLoading(List.of(10L, 20L));
        gameProgress.recordLoadCompletion(10L);

        // when
        boolean started = gameProgress.recordLoadCompletion(20L);

        // then
        assertThat(started).isTrue();
        assertThat(gameProgress.getPhase()).isEqualTo(GamePhase.PLAYING);
    }

    @Test
    @DisplayName("경기 시작 후 준비 완료를 다시 받아도 경기를 다시 시작하지 않는다")
    void ignoresCompletionAfterGameStarts() {
        // given
        GameProgress gameProgress = new GameProgress();
        gameProgress.tryBeginLoading(List.of(10L, 20L));
        gameProgress.recordLoadCompletion(10L);
        gameProgress.recordLoadCompletion(20L);

        // when
        boolean startedAgain = gameProgress.recordLoadCompletion(20L);

        // then
        assertThat(startedAgain).isFalse();
        assertThat(gameProgress.getPhase()).isEqualTo(GamePhase.PLAYING);
    }

    @Test
    @DisplayName("로딩 시작을 다시 요청해도 이미 준비한 참가자를 다시 기다리지 않는다")
    void keepsLoadingProgressOnRepeatedStart() {
        // given
        GameProgress gameProgress = new GameProgress();
        List<Long> participants = List.of(10L, 20L);
        gameProgress.tryBeginLoading(participants);
        gameProgress.recordLoadCompletion(10L);

        // when
        boolean beganAgain = gameProgress.tryBeginLoading(participants);
        boolean started = gameProgress.recordLoadCompletion(20L);

        // then
        assertThat(beganAgain).isFalse();
        assertThat(started).isTrue();
        assertThat(gameProgress.getPhase()).isEqualTo(GamePhase.PLAYING);
    }
}
