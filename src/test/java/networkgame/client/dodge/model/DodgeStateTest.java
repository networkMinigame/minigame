package networkgame.client.dodge.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.GamePlayerState;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DodgeStateTest {
    @Test
    @DisplayName("START의 실제 닉네임 색상 ID와 시작 좌표를 그대로 저장한다")
    void storesServerAssignedPlayers() {
        // given
        DodgeState state = new DodgeState();
        List<GamePlayerInfo> players =
                List.of(new GamePlayerInfo(3, "Dong9", 2, 1.5, 1.5), new GamePlayerInfo(1, "박지호", 0, 3.5, 3.5));

        // when
        boolean started = state.start(players);

        // then
        assertThat(started).isTrue();
        assertThat(state.findAll())
                .containsExactly(
                        new DodgePlayer(3, "Dong9", 2, 1.5, 1.5, Direction.DOWN),
                        new DodgePlayer(1, "박지호", 0, 3.5, 3.5, Direction.DOWN));
    }

    @Test
    @DisplayName("START를 다시 받아도 기존 참가자와 위치를 덮어쓰지 않는다")
    void ignoresDuplicateStart() {
        // given
        DodgeState state = new DodgeState();
        List<GamePlayerInfo> originalPlayers =
                List.of(new GamePlayerInfo(3, "Dong9", 2, 1.5, 1.5), new GamePlayerInfo(1, "박지호", 0, 3.5, 3.5));
        state.start(originalPlayers);
        List<GamePlayerInfo> repeatedPlayers = List.of(new GamePlayerInfo(3, "다른이름", 1, 3.5, 1.5));

        // when
        boolean restarted = state.start(repeatedPlayers);

        // then
        assertThat(restarted).isFalse();
        assertThat(state.findAll())
                .containsExactlyElementsOf(
                        originalPlayers.stream().map(DodgePlayer::atStart).toList());
    }

    @Test
    @DisplayName("시작 직후 퇴장한 플레이어는 ID로 제거한다")
    void removesDepartedPlayer() {
        // given
        DodgeState state = new DodgeState();
        GamePlayerInfo remaining = new GamePlayerInfo(3, "Dong9", 2, 1.5, 1.5);
        state.start(List.of(remaining, new GamePlayerInfo(1, "박지호", 0, 3.5, 3.5)));

        // when
        state.removeByPlayerId(1);

        // then
        assertThat(state.findAll()).containsExactly(DodgePlayer.atStart(remaining));
    }

    @Test
    @DisplayName("퇴장 후 중복 START를 받아도 나간 플레이어가 다시 생기지 않는다")
    void doesNotRestoreDepartedPlayer() {
        // given
        DodgeState state = new DodgeState();
        GamePlayerInfo remaining = new GamePlayerInfo(3, "Dong9", 2, 1.5, 1.5);
        List<GamePlayerInfo> players = List.of(remaining, new GamePlayerInfo(1, "박지호", 0, 3.5, 3.5));
        state.start(players);
        state.removeByPlayerId(1);

        // when
        state.start(players);

        // then
        assertThat(state.findAll()).containsExactly(DodgePlayer.atStart(remaining));
    }

    @Test
    @DisplayName("순서가 바뀐 이동 상태를 반복 수신해도 ID별 이름과 색상을 유지하고 좌표와 방향만 바꾼다")
    void updatesExistingPlayersById() {
        // given
        DodgeState state = new DodgeState();
        state.start(List.of(new GamePlayerInfo(3, "Dong9", 2, 1.5, 1.5), new GamePlayerInfo(1, "박지호", 0, 3.5, 3.5)));
        List<GamePlayerState> gamePlayerStates = List.of(
                new GamePlayerState(1, 2.5, 3.5, Direction.LEFT), new GamePlayerState(3, 1.5, 1.0, Direction.UP));

        // when
        state.applyMovement(gamePlayerStates);
        state.applyMovement(gamePlayerStates);

        // then
        assertThat(state.findAll())
                .containsExactly(
                        new DodgePlayer(3, "Dong9", 2, 1.5, 1.0, Direction.UP),
                        new DodgePlayer(1, "박지호", 0, 2.5, 3.5, Direction.LEFT));
    }

    @Test
    @DisplayName("목록에 없는 ID의 이동 상태는 무시한다")
    void ignoresMovementOfUnknownIds() {
        // given
        DodgeState state = new DodgeState();
        GamePlayerInfo remaining = new GamePlayerInfo(3, "Dong9", 2, 1.5, 1.5);
        state.start(List.of(remaining, new GamePlayerInfo(1, "박지호", 0, 3.5, 3.5)));
        state.removeByPlayerId(1);

        // when
        state.applyMovement(
                List.of(new GamePlayerState(1, 2, 3, Direction.UP), new GamePlayerState(9, 1, 2, Direction.LEFT)));

        // then
        assertThat(state.findAll()).containsExactly(DodgePlayer.atStart(remaining));
    }
}
