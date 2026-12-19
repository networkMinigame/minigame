package networkgame.server;

import static networkgame.server.DispatcherFixture.LOADING_START_MILLIS;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import networkgame.game.dodge.DodgeArena;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.GamePlayerState;
import networkgame.protocol.ServerMsg;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DispatcherMovementTest {

    @AutoClose
    private final DispatcherFixture fixture = new DispatcherFixture();

    @Test
    @DisplayName("이번 주기에 도착한 입력을 지난 시간 전체에 소급 적용하지 않는다")
    void doesNotApplyNewInputRetroactively() {
        // given
        fixture.startGameAtZero(100, 200);
        DodgeArena.Position before = startingPositionOf(0);
        fixture.sessions.receive(100, new ClientMsg.GameMoveInput(Set.of(Direction.RIGHT)));

        // when
        fixture.loop.tick(500);

        // then
        assertThat(positionOf(0)).isEqualTo(before);
    }

    @Test
    @DisplayName("경기 중에는 로비 좌표 MOVE를 반영하거나 다른 참가자에게 보내지 않는다")
    void ignoresLobbyCoordinatesDuringMatch() {
        // given
        fixture.startGameAtZero(100, 200);
        fixture.messages(200).clear();
        fixture.sessions.receive(100, new ClientMsg.Move(900, 500, Direction.RIGHT));

        // when
        fixture.loop.tick(500);

        // then
        assertThat(fixture.messages(200)).noneMatch(ServerMsg.Moved.class::isInstance);
        assertThat(positionOf(0)).isEqualTo(new DodgeArena.Position(1.5, 1.5));
    }

    @Test
    @DisplayName("로딩 중 받은 방향 입력은 경기 시작 뒤에도 남지 않는다")
    void ignoresInputDuringLoading() {
        // given
        fixture.prepareLobbyBeforeStart(100, 200);
        long loadingId = fixture.requestStart(100, LOADING_START_MILLIS);
        fixture.sessions.receive(100, new ClientMsg.GameMoveInput(Set.of(Direction.RIGHT)));
        fixture.loop.tick(0);
        fixture.completeLoading(loadingId, 0, 100, 200);

        // when
        fixture.loop.tick(500);

        // then
        assertThat(positionOf(0)).isEqualTo(new DodgeArena.Position(1.5, 1.5));
    }

    @Test
    @DisplayName("로비에서 보낸 경기 방향 입력은 시작 후에도 적용되지 않는다")
    void ignoresGameInputInLobby() {
        // given
        fixture.prepareLobbyBeforeStart(100, 200);
        fixture.sessions.receive(100, new ClientMsg.GameMoveInput(Set.of(Direction.RIGHT)));
        fixture.loop.tick(LOADING_START_MILLIS);
        long loadingId = fixture.requestStart(100, LOADING_START_MILLIS);
        fixture.completeLoading(loadingId, 0, 100, 200);

        // when
        fixture.loop.tick(500);

        // then
        assertThat(positionOf(0)).isEqualTo(new DodgeArena.Position(1.5, 1.5));
    }

    @Test
    @DisplayName("퇴장 후 늦게 온 입력으로 참가자가 상태 목록에 다시 나타나지 않는다")
    void excludesDepartedPlayerAfterLateInput() {
        // given
        // 한 명이 떠나도 경기가 계속돼야 늦은 입력을 처리한 뒤의 상태를 확인할 수 있다.
        fixture.startGameAtZero(100, 200, 300);
        fixture.sessions.receive(100, new ClientMsg.GameMoveInput(Set.of(Direction.RIGHT)));
        fixture.loop.tick(0);
        fixture.loop.tick(100);
        fixture.sessions.leave(100);
        fixture.loop.tick(100);
        fixture.messages(100).clear();
        fixture.messages(200).clear();

        // when
        fixture.sessions.receive(100, new ClientMsg.GameMoveInput(Set.of(Direction.DOWN)));
        fixture.loop.tick(600);

        // then
        assertThat(fixture.messages(200))
                .filteredOn(ServerMsg.GameMoveState.class::isInstance)
                .singleElement()
                .satisfies(serverMsg -> assertThat(((ServerMsg.GameMoveState) serverMsg).players())
                        .extracting(GamePlayerState::id)
                        .containsExactly(1, 2));
        assertThat(fixture.messages(100)).noneMatch(ServerMsg.GameMoveState.class::isInstance);
    }

    private DodgeArena.Position startingPositionOf(int playerId) {
        GamePlayerInfo player = fixture.messages(100).stream()
                .filter(ServerMsg.Start.class::isInstance)
                .map(ServerMsg.Start.class::cast)
                .findFirst()
                .orElseThrow()
                .players()
                .stream()
                .filter(info -> info.id() == playerId)
                .findFirst()
                .orElseThrow();
        return new DodgeArena.Position(player.x(), player.y());
    }

    private DodgeArena.Position positionOf(int playerId) {
        GamePlayerState player = fixture.messages(100).stream()
                .filter(ServerMsg.GameMoveState.class::isInstance)
                .map(ServerMsg.GameMoveState.class::cast)
                .reduce((previous, latest) -> latest)
                .orElseThrow()
                .players()
                .stream()
                .filter(state -> state.id() == playerId)
                .findFirst()
                .orElseThrow();
        return new DodgeArena.Position(player.x(), player.y());
    }
}
