package networkgame.server;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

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
    @DisplayName("로비에서 시작하면 경기 진행 단계가 된다")
    void startsFromLobby() {
        // given
        GameProgress progress = new GameProgress();

        // when
        boolean started = progress.startGameFromLobby();

        // then
        assertThat(started).isTrue();
        assertThat(progress.phase()).isEqualTo(GamePhase.PLAYING);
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
        assertThat(progress.phase()).isEqualTo(GamePhase.PLAYING);
    }
}
