package networkgame.server.lobby;

import static org.assertj.core.api.Assertions.assertThat;

import networkgame.lobby.LobbyWalkArea;
import networkgame.protocol.Direction;
import networkgame.protocol.PlayerInfo;
import networkgame.protocol.RejectReason;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PlayerManagerTest {
    @Test
    @DisplayName("입장 순서대로 서로 다른 고양이를 배정한다")
    void assignsCharactersInOrder() {
        // given
        PlayerManager manager = new PlayerManager();

        // when
        manager.register(100, "첫째");
        manager.register(200, "둘째");
        manager.register(300, "셋째");
        manager.register(400, "넷째");

        // then
        assertThat(manager.players()).extracting(PlayerInfo::character).containsExactly(0, 1, 2, 3);
    }

    @Test
    @DisplayName("퇴장으로 비워진 첫 고양이 번호를 재사용한다")
    void reusesAvailableCharacter() {
        // given
        PlayerManager manager = new PlayerManager();
        manager.register(100, "첫째");
        manager.register(200, "둘째");
        manager.register(300, "셋째");
        manager.remove(200);

        // when
        PlayerInfo newcomer = manager.register(400, "넷째");

        // then
        assertThat(newcomer.character()).isEqualTo(1);
        assertThat(newcomer.id()).isEqualTo(1);
    }

    @Test
    @DisplayName("새 참가자가 들어와도 기존 참가자의 고양이는 바뀌지 않는다")
    void preservesExistingCharacters() {
        // given
        PlayerManager manager = new PlayerManager();
        manager.register(100, "첫째");
        PlayerInfo existing = manager.register(200, "둘째");
        manager.remove(100);

        // when
        manager.register(300, "셋째");

        // then
        assertThat(manager.players()).contains(existing);
    }

    @Test
    @DisplayName("네 참가자 모두 로비 이동 범위 안에서 입장한다")
    void placesEveryPlayerInsideLobby() {
        // given
        PlayerManager manager = new PlayerManager();
        LobbyWalkArea area = LobbyWalkArea.standard();

        // when
        manager.register(100, "첫째");
        manager.register(200, "둘째");
        manager.register(300, "셋째");
        manager.register(400, "넷째");

        // then
        assertThat(manager.players()).hasSize(4).allMatch(player -> area.contains(player.x(), player.y()));
    }

    @Test
    @DisplayName("풀섬을 가로지르면 서버가 목적지를 저장하고 이동 목록에 넣는다")
    void acceptsMoveAcrossGrass() {
        // given
        PlayerManager manager = new PlayerManager();
        manager.register(100, "모카");
        manager.move(100, 430, 590, Direction.DOWN);
        manager.takeMovementUpdates();
        PlayerInfo destination = new PlayerInfo(0, "모카", 0, 310, 590, Direction.LEFT);

        // when
        manager.move(100, 310, 590, Direction.LEFT);

        // then
        assertThat(manager.players()).containsExactly(destination);
        assertThat(manager.takeMovementUpdates()).containsEntry(100L, destination);
    }

    @ParameterizedTest
    @ValueSource(strings = {"보리", "참가자0"})
    @DisplayName("정원이 차면 이름 중복보다 정원 초과를 먼저 알린다")
    void rejectsFifthPlayer(String name) {
        // given
        PlayerManager manager = new PlayerManager();
        for (int id = 0; id < 4; id++) {
            manager.register(id, "참가자" + id);
        }

        // when
        RejectReason rejection = manager.rejectionReason(name);

        // then
        assertThat(rejection).isEqualTo(RejectReason.FULL);
    }

    @Test
    @DisplayName("빈자리가 있어도 사용 중인 이름은 거절한다")
    void rejectsDuplicateName() {
        // given
        PlayerManager manager = new PlayerManager();
        manager.register(100, "모카");

        // when
        RejectReason reason = manager.rejectionReason("모카");

        // then
        assertThat(reason).isEqualTo(RejectReason.NAME_TAKEN);
    }
}
