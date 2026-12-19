package networkgame.client.screen.dodge.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import networkgame.game.dodge.DodgeArena;
import networkgame.protocol.Direction;
import networkgame.protocol.DogState;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.GamePlayerState;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DodgeStateTest {
    private static final DogState WARNING = new DogState(2, Direction.DOWN, 1, DogState.Phase.WARNING, 1.5, 0);
    private static final DogState CHARGE = new DogState(1, Direction.RIGHT, 3, DogState.Phase.CHARGING, 2, 3.5);

    @Test
    @DisplayName("여러 웨이브를 반복해서 받아도 예고와 돌진이 중복되지 않는다")
    void replacesRepeatedWaves() {
        // given
        DodgeState state = new DodgeState();
        state.start(List.of());
        List<DogState> waves = List.of(CHARGE, WARNING);
        state.replaceDogs(waves);

        // when
        state.replaceDogs(waves);

        // then
        assertThat(state.dogs()).containsExactly(CHARGE, WARNING);
    }

    @Test
    @DisplayName("목록에서 사라진 강아지를 지우고 같은 ID의 예고를 돌진으로 교체한다")
    void replacesWarningAndRemovesDepartedDog() {
        // given
        DodgeState state = new DodgeState();
        state.start(List.of());
        state.replaceDogs(List.of(CHARGE, WARNING));
        DogState next = new DogState(2, Direction.DOWN, 1, DogState.Phase.CHARGING, 1.5, 1);

        // when
        state.replaceDogs(List.of(next));

        // then
        assertThat(state.dogs()).containsExactly(next);
    }

    @Test
    @DisplayName("빈 목록은 모든 예고와 돌진을 지운다")
    void clearsAllDogs() {
        // given
        DodgeState state = new DodgeState();
        state.start(List.of());
        state.replaceDogs(List.of(CHARGE, WARNING));

        // when
        state.replaceDogs(List.of());

        // then
        assertThat(state.dogs()).isEmpty();
    }

    @Test
    @DisplayName("START 전에 받은 예고는 경기에 남지 않는다")
    void ignoresWavesBeforeStart() {
        // given
        DodgeState state = new DodgeState();
        state.replaceDogs(List.of(WARNING));

        // when
        state.start(List.of());

        // then
        assertThat(state.dogs()).isEmpty();
    }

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
        assertThat(state.players())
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
        assertThat(state.players())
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
        assertThat(state.players()).containsExactly(DodgePlayer.atStart(remaining));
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
        assertThat(state.players()).containsExactly(DodgePlayer.atStart(remaining));
    }

    @Test
    @DisplayName("순서가 바뀐 이동 상태를 반복 수신해도 ID별 이름과 색상을 유지하고 위치와 피격 상태를 서버 값으로 갱신한다")
    void updatesExistingPlayersById() {
        // given
        DodgeState state = new DodgeState();
        state.start(List.of(new GamePlayerInfo(3, "Dong9", 2, 1.5, 1.5), new GamePlayerInfo(1, "박지호", 0, 3.5, 3.5)));
        List<GamePlayerState> gamePlayerStates = List.of(
                new GamePlayerState(1, 2.5, 3.5, Direction.LEFT, 2, true),
                new GamePlayerState(3, 1.5, 1.0, Direction.UP, 1, false));

        // when
        state.applyPlayerStates(gamePlayerStates);
        state.applyPlayerStates(gamePlayerStates);

        // then
        assertThat(state.players())
                .containsExactly(
                        new DodgePlayer(3, "Dong9", 2, 1.5, 1.0, Direction.UP, 1, false),
                        new DodgePlayer(1, "박지호", 0, 2.5, 3.5, Direction.LEFT, 2, true));
    }

    @Test
    @DisplayName("같은 ID로 새 경기를 시작하면 목숨이 초기값으로 돌아온다")
    void restoresInitialLivesInNewMatch() {
        // given
        GamePlayerInfo player = new GamePlayerInfo(3, "구름", 0, 1.5, 1.5);
        DodgeState previousMatch = new DodgeState();
        previousMatch.start(List.of(player));
        previousMatch.applyPlayerStates(List.of(new GamePlayerState(3, 1.5, 1.5, Direction.DOWN, 1, false)));

        // when
        DodgeState newMatch = new DodgeState();
        newMatch.start(List.of(player));

        // then
        assertThat(newMatch.players()).extracting(DodgePlayer::lives).containsExactly(DodgeArena.INITIAL_LIVES);
    }

    @Test
    @DisplayName("목록에 없는 ID의 이동 상태는 무시한다")
    void ignoresStatesOfUnknownPlayers() {
        // given
        DodgeState state = new DodgeState();
        GamePlayerInfo remaining = new GamePlayerInfo(3, "Dong9", 2, 1.5, 1.5);
        state.start(List.of(remaining, new GamePlayerInfo(1, "박지호", 0, 3.5, 3.5)));
        state.removeByPlayerId(1);

        // when
        state.applyPlayerStates(
                List.of(new GamePlayerState(1, 2, 3, Direction.UP), new GamePlayerState(9, 1, 2, Direction.LEFT)));

        // then
        assertThat(state.players()).containsExactly(DodgePlayer.atStart(remaining));
    }
}
