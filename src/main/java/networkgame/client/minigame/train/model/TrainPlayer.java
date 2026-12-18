package networkgame.client.minigame.train.model;

import networkgame.game.train.TrainCarriage;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.GamePlayerState;

/** walking은 프로토콜에 없는 값이라 클라이언트가 직전 좌표와 비교해 정한다. */
public record TrainPlayer(int playerId, double x, double y, Direction direction, boolean walking) {

    static TrainPlayer atStart(GamePlayerInfo startingPlayer) {
        return new TrainPlayer(
                startingPlayer.id(), startingPlayer.x(), startingPlayer.y(), TrainCarriage.START_FACING, false);
    }

    TrainPlayer moveTo(GamePlayerState gamePlayerState) {
        boolean walking = gamePlayerState.x() != x || gamePlayerState.y() != y;
        return new TrainPlayer(
                playerId, gamePlayerState.x(), gamePlayerState.y(), gamePlayerState.direction(), walking);
    }
}
