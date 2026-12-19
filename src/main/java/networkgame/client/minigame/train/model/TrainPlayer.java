package networkgame.client.minigame.train.model;

import networkgame.game.train.carriage.TrainCarriage;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.GamePlayerState;

/**
 * startOrder는 START 명단에서의 순서(0부터), character는 로비에서 고른 고양이 번호다.
 * walking은 프로토콜에 없는 값이라 클라이언트가 직전 좌표와 비교해 정한다.
 */
public record TrainPlayer(
        int playerId, int startOrder, int character, double x, double y, Direction direction, boolean walking) {

    static TrainPlayer atStart(GamePlayerInfo startingPlayer, int startOrder) {
        return new TrainPlayer(
                startingPlayer.id(),
                startOrder,
                startingPlayer.character(),
                startingPlayer.x(),
                startingPlayer.y(),
                TrainCarriage.START_FACING,
                false);
    }

    TrainPlayer moveTo(GamePlayerState gamePlayerState) {
        boolean walking = gamePlayerState.x() != x || gamePlayerState.y() != y;
        return new TrainPlayer(
                playerId,
                startOrder,
                character,
                gamePlayerState.x(),
                gamePlayerState.y(),
                gamePlayerState.direction(),
                walking);
    }
}
