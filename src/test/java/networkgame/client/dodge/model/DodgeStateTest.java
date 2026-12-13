package networkgame.client.dodge.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import networkgame.protocol.GamePlayerInfo;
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
        assertThat(state.findAll()).containsExactlyElementsOf(players);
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
        assertThat(state.findAll()).containsExactlyElementsOf(originalPlayers);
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
        assertThat(state.findAll()).containsExactly(remaining);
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
        assertThat(state.findAll()).containsExactly(remaining);
    }
}
