package networkgame.client.screen.lobby.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.List;
import networkgame.protocol.Direction;
import networkgame.protocol.MessageCodec;
import networkgame.protocol.ServerMsg;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LobbyStateTest {
    @Test
    @DisplayName("같은 캐릭터를 고른 플레이어도 서로 다른 ID로 로비에 표시된다")
    void addsPlayersById() {
        // given
        LobbyState state = new LobbyState();
        Player player = new Player(7, "모카", 0, 100, 200, Direction.DOWN, false, false);
        Player guest = new Player(8, "구름", 0, 200, 300, Direction.LEFT, false, false);
        state.save(player);

        // when
        state.save(guest);

        // then
        assertThat(state.findAll()).containsExactly(player, guest);
    }

    @Test
    @DisplayName("플레이어가 나가면 로비 목록에서 사라진다")
    void removesPlayer() {
        // given
        LobbyState state = new LobbyState();
        Player player = new Player(7, "모카", 0, 100, 200, Direction.DOWN, false, false);
        state.save(player);

        // when
        state.removeByPlayerId(player.playerId());

        // then
        assertThat(state.findAll()).isEmpty();
    }

    @Test
    @DisplayName("플레이어가 움직이면 위치와 방향이 바뀌고 걷는 그림이 된다")
    void movesPlayer() {
        // given
        LobbyState state = new LobbyState();
        Player player = new Player(7, "모카", 0, 100, 200, Direction.DOWN, false, false);
        state.save(player);

        // when
        state.moveTo(player.playerId(), 110, 200, Direction.RIGHT);

        // then
        assertThat(state.findAll()).containsExactly(new Player(7, "모카", 0, 110, 200, Direction.RIGHT, true, false));
    }

    @Test
    @DisplayName("같은 좌표로 옮기면 방향은 바뀌고 멈춘 그림이 된다")
    void stopsWhenPositionUnchanged() {
        // given
        Player walking = new Player(7, "모카", 0, 100, 200, Direction.RIGHT, true, false);

        // when
        Player stopped = walking.moveTo(100, 200, Direction.UP);

        // then
        assertThat(stopped).isEqualTo(new Player(7, "모카", 0, 100, 200, Direction.UP, false, false));
    }

    @Test
    @DisplayName("준비한 플레이어가 움직여도 준비 상태는 그대로다")
    void keepsReadyWhenMoving() {
        // given
        Player ready = new Player(7, "모카", 0, 100, 200, Direction.DOWN, false, true);

        // when
        Player moved = ready.moveTo(110, 200, Direction.RIGHT);

        // then
        assertThat(moved.ready()).isTrue();
    }

    @Test
    @DisplayName("준비 상태를 바꾸면 위치와 걷기 상태는 그대로다")
    void changesOnlyReady() {
        // given
        Player walking = new Player(7, "모카", 0, 100, 200, Direction.RIGHT, true, false);

        // when
        Player ready = walking.withReady(true);

        // then
        assertThat(ready).isEqualTo(new Player(7, "모카", 0, 100, 200, Direction.RIGHT, true, true));
    }

    @Test
    @DisplayName("READY_STATE의 목록에 있는 플레이어만 준비로 표시한다")
    void marksListedPlayersReady() {
        // given
        LobbyState state = new LobbyState();
        state.save(new Player(0, "모카", 0, 100, 200, Direction.DOWN, false, false));
        state.save(new Player(1, "구름", 1, 200, 200, Direction.DOWN, false, false));

        // when
        state.updateReady(List.of(0));

        // then
        assertThat(state.findAll()).extracting(Player::ready).containsExactly(true, false);
    }

    @Test
    @DisplayName("READY_STATE의 목록에서 빠진 플레이어는 준비를 푼다")
    void clearsReadyOfUnlistedPlayers() {
        // given
        LobbyState state = new LobbyState();
        state.save(new Player(0, "모카", 0, 100, 200, Direction.DOWN, false, true));
        state.save(new Player(1, "구름", 1, 200, 200, Direction.DOWN, false, true));

        // when
        state.updateReady(List.of(0));

        // then
        assertThat(state.findAll()).extracting(Player::ready).containsExactly(true, false);
    }

    @Test
    @DisplayName("READY_STATE의 방장 id가 내 id면 내가 방장이다")
    void recognizesLocalHost() {
        // given
        LobbyState state = new LobbyState();
        state.welcome(1, List.of());

        // when
        state.changeHost(1);

        // then
        assertThat(state.isLocalHost()).isTrue();
    }

    @Test
    @DisplayName("혼자 있으면 준비했어도 시작할 수 없다")
    void cannotStartAlone() {
        // given
        LobbyState state = new LobbyState();
        state.save(new Player(0, "모카", 0, 100, 200, Direction.DOWN, false, false));

        // when
        state.updateReady(List.of(0));

        // then
        assertThat(state.canEnableStartButton()).isFalse();
    }

    @Test
    @DisplayName("준비하지 않은 참가자가 있으면 시작할 수 없다")
    void cannotStartBeforeAllReady() {
        // given
        LobbyState state = new LobbyState();
        state.save(new Player(0, "모카", 0, 100, 200, Direction.DOWN, false, false));
        state.save(new Player(1, "구름", 1, 200, 200, Direction.DOWN, false, false));

        // when
        state.updateReady(List.of(0));

        // then
        assertThat(state.canEnableStartButton()).isFalse();
    }

    @Test
    @DisplayName("2명 이상이 모두 준비하면 시작할 수 있다")
    void canStartWhenAllReady() {
        // given
        LobbyState state = new LobbyState();
        state.save(new Player(0, "모카", 0, 100, 200, Direction.DOWN, false, false));
        state.save(new Player(1, "구름", 1, 200, 200, Direction.DOWN, false, false));

        // when
        state.updateReady(List.of(0, 1));

        // then
        assertThat(state.canEnableStartButton()).isTrue();
    }

    @Test
    @DisplayName("목록에 없는 플레이어를 옮기면 아무도 생기지 않는다")
    void ignoresUnknownPlayer() {
        // given
        LobbyState state = new LobbyState();

        // when
        state.moveTo(7, 110, 200, Direction.RIGHT);

        // then
        assertThat(state.findAll()).isEmpty();
    }

    @Test
    @DisplayName("WELCOME을 받기 전에는 내 플레이어가 없다")
    void hasNoLocalPlayerBeforeWelcome() {
        // given
        LobbyState state = new LobbyState();

        // when
        Player localPlayer = state.findLocalPlayer();

        // then
        assertThat(localPlayer).isNull();
    }

    @Test
    @DisplayName("JOINED를 받으면 새 접속자가 로비에 생긴다")
    void addsJoinedPlayer() {
        // given
        LobbyState state = new LobbyState();
        ServerMsg.Joined joined = (ServerMsg.Joined) MessageCodec.decodeServer("{\"type\":\"JOINED\",\"player\":"
                + "{\"id\":2,\"name\":\"보리\",\"character\":1,\"x\":1076.0,\"y\":470.0,\"direction\":\"DOWN\"}}");

        // when
        state.save(Player.from(joined.player()));

        // then
        assertThat(state.findAll()).containsExactly(new Player(2, "보리", 1, 1076, 470, Direction.DOWN, false, false));
    }

    @Test
    @DisplayName("WELCOME을 받으면 접속자 전원이 로비에 생기고 받은 id가 내 플레이어가 된다")
    void welcomesPlayers() {
        // given
        LobbyState state = new LobbyState();
        ServerMsg.Welcome welcome = (ServerMsg.Welcome)
                MessageCodec.decodeServer(
                        "{\"type\":\"WELCOME\",\"id\":1,\"players\":["
                                + "{\"id\":0,\"name\":\"모카\",\"character\":2,\"x\":836.0,\"y\":470.0,\"direction\":\"DOWN\"},"
                                + "{\"id\":1,\"name\":\"구름\",\"character\":0,\"x\":956.0,\"y\":470.0,\"direction\":\"DOWN\"}]}");

        // when
        state.welcome(welcome.id(), welcome.players());

        // then
        assertThat(state.findAll())
                .containsExactly(
                        new Player(0, "모카", 2, 836, 470, Direction.DOWN, false, false),
                        new Player(1, "구름", 0, 956, 470, Direction.DOWN, false, false));
        assertThat(state.findLocalPlayer()).isEqualTo(new Player(1, "구름", 0, 956, 470, Direction.DOWN, false, false));
    }

    @Test
    @DisplayName("다른 플레이어의 MOVED를 받으면 그 위치와 방향으로 걷는다")
    void movesRemotePlayer() {
        // given
        LobbyState state = new LobbyState();
        state.save(new Player(8, "구름", 0, 100, 200, Direction.DOWN, false, false));

        // when
        state.moveRemote(8, 110, 200, Direction.RIGHT, 0);

        // then
        assertThat(state.findByPlayerId(8)).isEqualTo(new Player(8, "구름", 0, 110, 200, Direction.RIGHT, true, false));
    }

    @Test
    @DisplayName("MOVED가 끊긴 지 100ms가 안 됐으면 계속 걷는다")
    void keepsWalkingBeforeIdle() {
        // given
        LobbyState state = new LobbyState();
        state.save(new Player(8, "구름", 0, 100, 200, Direction.DOWN, false, false));
        state.moveRemote(8, 110, 200, Direction.RIGHT, 0);

        // when
        state.stopIdleRemotePlayers(LobbyState.REMOTE_IDLE_MILLS - 1);

        // then
        assertThat(state.findByPlayerId(8).walking()).isTrue();
    }

    @Test
    @DisplayName("MOVED가 100ms 끊기면 마지막 위치와 방향으로 멈춘다")
    void stopsRemotePlayerWhenIdle() {
        // given
        LobbyState state = new LobbyState();
        state.save(new Player(8, "구름", 0, 100, 200, Direction.DOWN, false, false));
        state.moveRemote(8, 110, 200, Direction.RIGHT, 0);

        // when
        state.stopIdleRemotePlayers(LobbyState.REMOTE_IDLE_MILLS);

        // then
        assertThat(state.findByPlayerId(8)).isEqualTo(new Player(8, "구름", 0, 110, 200, Direction.RIGHT, false, false));
    }

    @Test
    @DisplayName("다른 플레이어가 멈춰도 걷고 있는 내 고양이는 그대로 둔다")
    void keepsLocalPlayerWalkingWhenRemoteStops() {
        // given
        LobbyState state = new LobbyState();
        state.welcome(7, List.of());
        state.save(new Player(7, "모카", 0, 500, 500, Direction.RIGHT, true, false));
        state.save(new Player(8, "구름", 0, 100, 200, Direction.DOWN, false, false));
        state.moveRemote(8, 110, 200, Direction.RIGHT, 0);

        // when
        state.stopIdleRemotePlayers(LobbyState.REMOTE_IDLE_MILLS);

        // then
        assertThat(state.findLocalPlayer().walking()).isTrue();
    }

    @Test
    @DisplayName("퇴장한 플레이어를 제거해도 다른 참가자는 로비에 남는다")
    void preservesOtherPlayersOnLeave() {
        // given
        LobbyState state = new LobbyState();
        Player departed = new Player(7, "모카", 0, 100, 200, Direction.DOWN, false, false);
        Player remaining = new Player(8, "구름", 0, 200, 300, Direction.LEFT, false, false);
        state.save(departed);
        state.save(remaining);

        // when
        state.removeByPlayerId(departed.playerId());

        // then
        assertThat(state.findAll()).containsExactly(remaining);
    }

    @Test
    @DisplayName("이미 퇴장한 플레이어를 다시 제거해도 남은 참가자는 유지된다")
    void ignoresRepeatedRemoval() {
        // given
        LobbyState state = new LobbyState();
        Player departed = new Player(7, "모카", 0, 100, 200, Direction.DOWN, false, false);
        Player remaining = new Player(8, "구름", 0, 200, 300, Direction.LEFT, false, false);
        state.save(departed);
        state.save(remaining);
        state.removeByPlayerId(departed.playerId());

        // when
        state.removeByPlayerId(departed.playerId());

        // then
        assertThat(state.findAll()).containsExactly(remaining);
    }

    @Test
    @DisplayName("WELCOME으로 받은 내 플레이어 ID를 돌려준다")
    void returnsLocalPlayerIdFromWelcome() {
        // given
        LobbyState state = new LobbyState();

        // when
        state.welcome(7, List.of());

        // then
        assertThat(state.localPlayerId()).isEqualTo(7);
    }

    @Test
    @DisplayName("WELCOME을 받기 전에는 내 플레이어 ID를 조회할 수 없다")
    void rejectsLocalPlayerIdBeforeWelcome() {
        // given
        LobbyState state = new LobbyState();

        // when
        Throwable thrown = catchThrowable(state::localPlayerId);

        // then
        assertThat(thrown).isInstanceOf(IllegalStateException.class);
    }
}
