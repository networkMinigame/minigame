package networkgame.client.dodge.model;

import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.GamePlayerState;

public record DodgePlayer(int id, String name, int character, double x, double y, Direction direction) {
    static DodgePlayer atStart(GamePlayerInfo player) {
        return new DodgePlayer(player.id(), player.name(), player.character(), player.x(), player.y(), Direction.DOWN);
    }

    DodgePlayer withMovement(GamePlayerState movement) {
        return new DodgePlayer(id, name, character, movement.x(), movement.y(), movement.direction());
    }
}
