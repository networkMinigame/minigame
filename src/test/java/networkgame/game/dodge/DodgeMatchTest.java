package networkgame.game.dodge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.ArrayList;
import java.util.List;
import networkgame.protocol.Direction;
import networkgame.protocol.PlayerInfo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DodgeMatchTest {
    @Test
    @DisplayName("입력 순서대로 참가자 정보와 시작점을 연결한다")
    void assignsPositionsInRosterOrder() {
        // given
        List<PlayerInfo> players = List.of(
                new PlayerInfo(8, "구름", 2, 900, 470, Direction.DOWN),
                new PlayerInfo(3, "모카", 1, 800, 470, Direction.LEFT));

        // when
        DodgeMatch match = new DodgeMatch(players);

        // then
        assertThat(match.participants())
                .containsExactly(
                        new DodgeMatch.Participant(8, "구름", 2, new DodgeArena.Position(1.5, 1.5), Direction.DOWN),
                        new DodgeMatch.Participant(3, "모카", 1, new DodgeArena.Position(3.5, 3.5), Direction.DOWN));
    }

    @Test
    @DisplayName("경기를 만들어도 로비의 원래 좌표는 유지된다")
    void preservesLobbyCoordinates() {
        // given
        PlayerInfo first = new PlayerInfo(0, "모카", 0, 836, 470, Direction.DOWN);
        PlayerInfo second = new PlayerInfo(1, "구름", 1, 956, 470, Direction.LEFT);
        List<PlayerInfo> players = new ArrayList<>(List.of(first, second));

        // when
        new DodgeMatch(players);

        // then
        assertThat(players).containsExactly(first, second);
    }

    @Test
    @DisplayName("생성 후 로비 목록이 바뀌어도 경기 명단은 유지된다")
    void snapshotsRoster() {
        // given
        List<PlayerInfo> players = new ArrayList<>(List.of(
                new PlayerInfo(0, "모카", 0, 836, 470, Direction.DOWN),
                new PlayerInfo(1, "구름", 1, 956, 470, Direction.DOWN)));
        DodgeMatch match = new DodgeMatch(players);

        // when
        players.clear();

        // then
        assertThat(match.participants())
                .extracting(DodgeMatch.Participant::name)
                .containsExactly("모카", "구름");
    }

    @Test
    @DisplayName("같은 내부 ID를 가진 참가자를 중복 등록하지 않는다")
    void rejectsDuplicateId() {
        // given
        List<PlayerInfo> players = List.of(
                new PlayerInfo(7, "모카", 0, 836, 470, Direction.DOWN),
                new PlayerInfo(7, "구름", 1, 956, 470, Direction.DOWN));

        // when
        Throwable thrown = catchThrowable(() -> new DodgeMatch(players));

        // then
        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("3명 참가자의 ID 이름 색상과 시작점 매핑을 유지한다")
    void preserves3PlayerMapping() {
        // given
        List<PlayerInfo> players = new ArrayList<>();
        for (int index = 0; index < 3; index++) {
            players.add(new PlayerInfo(index, "참가자" + index, index, 836, 470, Direction.DOWN));
        }

        // when
        DodgeMatch match = new DodgeMatch(players);

        // then
        assertThat(match.participants())
                .containsExactly(
                        new DodgeMatch.Participant(0, "참가자0", 0, new DodgeArena.Position(1.5, 1.5), Direction.DOWN),
                        new DodgeMatch.Participant(1, "참가자1", 1, new DodgeArena.Position(3.5, 3.5), Direction.DOWN),
                        new DodgeMatch.Participant(2, "참가자2", 2, new DodgeArena.Position(3.5, 1.5), Direction.DOWN));
    }

    @Test
    @DisplayName("4명 참가자의 ID 이름 색상과 시작점 매핑을 유지한다")
    void preserves4PlayerMapping() {
        // given
        List<PlayerInfo> players = new ArrayList<>();
        for (int index = 0; index < 4; index++) {
            players.add(new PlayerInfo(index, "참가자" + index, index, 836, 470, Direction.DOWN));
        }

        // when
        DodgeMatch match = new DodgeMatch(players);

        // then
        assertThat(match.participants())
                .containsExactly(
                        new DodgeMatch.Participant(0, "참가자0", 0, new DodgeArena.Position(1.5, 1.5), Direction.DOWN),
                        new DodgeMatch.Participant(1, "참가자1", 1, new DodgeArena.Position(3.5, 3.5), Direction.DOWN),
                        new DodgeMatch.Participant(2, "참가자2", 2, new DodgeArena.Position(3.5, 1.5), Direction.DOWN),
                        new DodgeMatch.Participant(3, "참가자3", 3, new DodgeArena.Position(1.5, 3.5), Direction.DOWN));
    }

    @Test
    @DisplayName("같은 참가자 목록으로 생성하면 같은 시작 배치를 얻는다")
    void reproducesPlacement() {
        // given
        List<PlayerInfo> players = List.of(
                new PlayerInfo(0, "모카", 2, 836, 470, Direction.DOWN),
                new PlayerInfo(1, "구름", 1, 956, 470, Direction.DOWN));
        DodgeMatch first = new DodgeMatch(players);

        // when
        DodgeMatch repeated = new DodgeMatch(players);

        // then
        assertThat(repeated.participants()).containsExactlyElementsOf(first.participants());
    }

    @Test
    @DisplayName("참가자가 한 명이면 경기를 생성하지 않는다")
    void rejectsMatchWithOnePlayer() {
        // given
        List<PlayerInfo> players = List.of(new PlayerInfo(0, "모카", 0, 836, 470, Direction.DOWN));

        // when
        Throwable thrown = catchThrowable(() -> new DodgeMatch(players));

        // then
        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("참가자가 다섯 명이면 경기를 생성하지 않는다")
    void rejectsMatchWithFivePlayers() {
        // given
        List<PlayerInfo> players = new ArrayList<>();
        for (int index = 0; index < 5; index++) {
            players.add(new PlayerInfo(index, "참가자" + index, index % 4, 836, 470, Direction.DOWN));
        }

        // when
        Throwable thrown = catchThrowable(() -> new DodgeMatch(players));

        // then
        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }
}
