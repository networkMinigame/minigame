package networkgame.game;

import java.util.Arrays;
import java.util.List;
import java.util.random.RandomGenerator;
import networkgame.game.dodge.DodgeArena;
import networkgame.game.dodge.DodgeMatch;
import networkgame.game.train.TrainMatch;
import networkgame.game.train.carriage.TrainCarriage;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.PlayerInfo;

public final class MiniGameFactory {
    private MiniGameFactory() {}

    /** 이 인원으로 시작할 수 있는 종류를 선언 순서대로 반환한다. */
    public static List<MiniGameType> startableTypes(int playerCount) {
        return Arrays.stream(MiniGameType.values())
                .filter(type -> canStartWith(type, playerCount))
                .toList();
    }

    private static boolean canStartWith(MiniGameType type, int playerCount) {
        return switch (type) {
            case DODGE -> DodgeArena.canStartWith(playerCount);
            case TRAIN -> TrainCarriage.canStartWith(playerCount);
        };
    }

    public static MiniGame create(MiniGameType type, List<PlayerInfo> players, RandomGenerator randomGenerator) {
        return switch (type) {
            case DODGE -> new DodgeMatch(players, randomGenerator);
            case TRAIN -> new TrainMatch(players, randomGenerator);
        };
    }
}
