package networkgame.game.dodge;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import networkgame.game.MiniGame;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerState;
import networkgame.protocol.PlayerInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class DodgePlayerStateTest {
    private DodgeMatch dodgeMatch;

    @BeforeEach
    void createMatch() {
        dodgeMatch = new DodgeMatch(List.of(
                new PlayerInfo(7, "첫째", 2, 900, 470, Direction.UP),
                new PlayerInfo(3, "둘째", 1, 800, 470, Direction.LEFT)));
    }

    @Test
    @DisplayName("공통 게임 인터페이스로 경기 시작 좌표와 DOWN 방향을 조회한다")
    void exportsInitialStateThroughMiniGame() {
        // given
        MiniGame game = dodgeMatch;

        // when
        List<GamePlayerState> states = game.playerMoveStates();

        // then
        assertThat(states)
                .containsExactly(
                        new GamePlayerState(7, 1.5, 1.5, Direction.DOWN, 3, false),
                        new GamePlayerState(3, 3.5, 3.5, Direction.DOWN, 3, false));
    }

    @ParameterizedTest
    @EnumSource(Direction.class)
    @DisplayName("경기 갱신 시 입력한 방향을 바라보는 방향으로 저장한다")
    void savesFacingDirectionOnUpdate(Direction direction) {
        // given
        dodgeMatch.setPressedDirections(7, Set.of(direction));

        // when
        dodgeMatch.updateGame(100);

        // then
        assertThat(stateOf(7).direction()).isEqualTo(direction);
    }

    @Test
    @DisplayName("방향 입력을 저장하기만 하면 갱신 전 바라보는 방향은 바뀌지 않는다")
    void waitsForGameUpdateBeforeChangingFacing() {
        // when
        dodgeMatch.setPressedDirections(7, Set.of(Direction.RIGHT));

        // then
        assertThat(stateOf(7).direction()).isEqualTo(Direction.DOWN);
    }

    @ParameterizedTest
    @CsvSource({"UP,LEFT", "UP,RIGHT", "DOWN,LEFT", "DOWN,RIGHT"})
    @DisplayName("대각선 입력은 좌우 방향을 바라본다")
    void facesHorizontalDirectionForDiagonalInput(Direction vertical, Direction horizontal) {
        // given
        dodgeMatch.setPressedDirections(7, Set.of(vertical, horizontal));

        // when
        dodgeMatch.updateGame(100);

        // then
        assertThat(stateOf(7).direction()).isEqualTo(horizontal);
    }

    @Test
    @DisplayName("키를 놓으면 마지막으로 바라본 방향을 유지한다")
    void preservesFacingWhenKeysReleased() {
        // given
        dodgeMatch.setPressedDirections(7, Set.of(Direction.RIGHT));
        dodgeMatch.updateGame(100);

        // when
        dodgeMatch.setPressedDirections(7, Set.of());
        dodgeMatch.updateGame(100);

        // then
        assertThat(stateOf(7).direction()).isEqualTo(Direction.RIGHT);
    }

    @Test
    @DisplayName("반대 방향 입력이 모두 상쇄되면 마지막 방향을 유지한다")
    void preservesFacingForCancelledInput() {
        // given
        dodgeMatch.setPressedDirections(7, Set.of(Direction.RIGHT));
        dodgeMatch.updateGame(100);

        // when
        dodgeMatch.setPressedDirections(7, EnumSet.allOf(Direction.class));
        dodgeMatch.updateGame(100);

        // then
        assertThat(stateOf(7).direction()).isEqualTo(Direction.RIGHT);
    }

    @Test
    @DisplayName("경계에서 좌표가 같아도 새 입력 방향으로 돌아본다")
    void changesFacingAtBlockedBoundary() {
        // given
        dodgeMatch.setPressedDirections(7, Set.of(Direction.LEFT, Direction.UP));
        dodgeMatch.updateGame(10_000);
        GamePlayerState before = stateOf(7);

        // when
        dodgeMatch.setPressedDirections(7, Set.of(Direction.UP));
        dodgeMatch.updateGame(100);

        // then
        GamePlayerState after = stateOf(7);
        assertThat(after.x()).isEqualTo(before.x());
        assertThat(after.y()).isEqualTo(before.y());
        assertThat(after.direction()).isEqualTo(Direction.UP);
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4})
    @DisplayName("상태 목록은 입력한 참가자의 위치와 방향만 갱신한다")
    void exportsIndependentPlayerStates(int playerCount) {
        // given
        List<PlayerInfo> players = new ArrayList<>();
        for (int index = 0; index < playerCount; index++) {
            players.add(new PlayerInfo(10 + index, "참가자" + index, index, 0, 0, Direction.DOWN));
        }
        DodgeMatch populated = new DodgeMatch(players);
        List<GamePlayerState> before = populated.playerMoveStates();
        int targetIndex = playerCount - 1;
        populated.setPressedDirections(10 + targetIndex, Set.of(Direction.RIGHT));

        // when
        populated.updateGame(100);
        List<GamePlayerState> after = populated.playerMoveStates();

        // then
        assertThat(after).hasSize(playerCount);
        for (int index = 0; index < playerCount; index++) {
            if (index == targetIndex) {
                assertThat(after.get(index))
                        .isEqualTo(new GamePlayerState(
                                10 + index,
                                before.get(index).x() + 0.2,
                                before.get(index).y(),
                                Direction.RIGHT,
                                3,
                                false));
            } else {
                assertThat(after.get(index)).isEqualTo(before.get(index));
            }
        }
    }

    @Test
    @DisplayName("조회한 상태 목록은 이후 경기 갱신으로 변하지 않는다")
    void preservesEarlierStateSnapshot() {
        // given
        MiniGame game = dodgeMatch;
        List<GamePlayerState> before = game.playerMoveStates();
        game.setPressedDirections(7, Set.of(Direction.RIGHT));

        // when
        game.updateGame(100);

        // then
        assertThat(before)
                .containsExactly(
                        new GamePlayerState(7, 1.5, 1.5, Direction.DOWN, 3, false),
                        new GamePlayerState(3, 3.5, 3.5, Direction.DOWN, 3, false));
    }

    private GamePlayerState stateOf(int playerId) {
        return dodgeMatch.playerMoveStates().stream()
                .filter(player -> player.id() == playerId)
                .findFirst()
                .orElseThrow();
    }
}
