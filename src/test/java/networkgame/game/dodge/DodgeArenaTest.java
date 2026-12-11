package networkgame.game.dodge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DodgeArenaTest {
    @Test
    @DisplayName("2명의 시작점은 겹치지 않고 경기장 안에 있다")
    void places2Players() {
        // given
        int playerCount = 2;

        // when
        List<DodgeArena.Position> positions = DodgeArena.startingPositionsFor(playerCount);

        // then
        assertThat(positions).hasSize(playerCount).doesNotHaveDuplicates();
        assertThat(positions).allSatisfy(position -> {
            assertThat(position.x()).isBetween(0.0, (double) DodgeArena.GRID_SIZE);
            assertThat(position.y()).isBetween(0.0, (double) DodgeArena.GRID_SIZE);
        });
    }

    @Test
    @DisplayName("3명의 시작점은 겹치지 않고 경기장 안에 있다")
    void places3Players() {
        // given
        int playerCount = 3;

        // when
        List<DodgeArena.Position> positions = DodgeArena.startingPositionsFor(playerCount);

        // then
        assertThat(positions).hasSize(playerCount).doesNotHaveDuplicates();
        assertThat(positions).allSatisfy(position -> {
            assertThat(position.x()).isBetween(0.0, (double) DodgeArena.GRID_SIZE);
            assertThat(position.y()).isBetween(0.0, (double) DodgeArena.GRID_SIZE);
        });
    }

    @Test
    @DisplayName("4명의 시작점은 겹치지 않고 경기장 안에 있다")
    void places4Players() {
        // given
        int playerCount = 4;

        // when
        List<DodgeArena.Position> positions = DodgeArena.startingPositionsFor(playerCount);

        // then
        assertThat(positions).hasSize(playerCount).doesNotHaveDuplicates();
        assertThat(positions).allSatisfy(position -> {
            assertThat(position.x()).isBetween(0.0, (double) DodgeArena.GRID_SIZE);
            assertThat(position.y()).isBetween(0.0, (double) DodgeArena.GRID_SIZE);
        });
    }

    @Test
    @DisplayName("1명으로는 경기 시작 위치를 배정하지 않는다")
    void rejects1Players() {
        // given
        int playerCount = 1;

        // when
        Throwable thrown = catchThrowable(() -> DodgeArena.startingPositionsFor(playerCount));

        // then
        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("5명으로는 경기 시작 위치를 배정하지 않는다")
    void rejects5Players() {
        // given
        int playerCount = 5;

        // when
        Throwable thrown = catchThrowable(() -> DodgeArena.startingPositionsFor(playerCount));

        // then
        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }
}
