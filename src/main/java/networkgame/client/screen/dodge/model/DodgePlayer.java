package networkgame.client.screen.dodge.model;

import networkgame.game.dodge.DodgeArena;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.GamePlayerState;

public record DodgePlayer(
        int id, String name, int character, double x, double y, Direction direction, int lives, boolean invulnerable) {
    public DodgePlayer(int id, String name, int character, double x, double y, Direction direction) {
        this(id, name, character, x, y, direction, DodgeArena.INITIAL_LIVES, false);
    }

    public boolean isEliminated() {
        return lives == 0;
    }

    static DodgePlayer atStart(GamePlayerInfo player) {
        return new DodgePlayer(player.id(), player.name(), player.character(), player.x(), player.y(), Direction.DOWN);
    }

    DodgePlayer withGameState(GamePlayerState state) {
        return new DodgePlayer(
                id, name, character, state.x(), state.y(), state.direction(), state.lives(), state.invulnerable());
    }
}
