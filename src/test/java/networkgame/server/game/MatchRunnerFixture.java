package networkgame.server.game;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.SequencedMap;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerState;
import networkgame.protocol.LoadingTiming;
import networkgame.protocol.PlayerInfo;
import networkgame.protocol.ServerMsg;
import networkgame.server.session.Outbound;

final class MatchRunnerFixture {
    static final long LOADING_DEADLINE = LoadingTiming.LOADING_TIMEOUT_MILLIS - LoadingTiming.MIN_LOADING_MILLIS;
    static final long SEND_INTERVAL = 33;
    final SequencedMap<Long, PlayerInfo> joinedPlayers = new LinkedHashMap<>();
    final GameManager gameManager;
    final MatchRunner matchRunner;

    MatchRunnerFixture() {
        this(FixedIndexRandom.pickingDodge());
    }

    MatchRunnerFixture(FixedIndexRandom random) {
        gameManager = new GameManager(random);
        matchRunner = new MatchRunner(gameManager, joinedPlayers);
    }

    static List<Long> recipients(Outbound outbound) {
        return ((Outbound.Send) outbound).sessionIds();
    }

    List<Long> sessions() {
        return List.copyOf(joinedPlayers.keySet());
    }

    List<Outbound> load(int count) {
        for (int id = 0; id < count; id++) {
            joinedPlayers.put(100L + id, new PlayerInfo(id, "참가자" + id, id, 836, 470, Direction.DOWN));
        }
        return matchRunner.tryStartGame(100, -LoadingTiming.MIN_LOADING_MILLIS);
    }

    void completeLoading(int count) {
        load(count);
        sessions().forEach(id -> gameManager.completeLoading(id, 1));
    }

    List<Outbound> start(int count) {
        completeLoading(count);
        return matchRunner.startLoadedGame(0);
    }

    List<Outbound> statesAt(long nowMillis) {
        matchRunner.updateCurrentGame(nowMillis);
        return matchRunner.gameStatesIfDue(nowMillis);
    }

    static ServerMsg message(Outbound outbound) {
        return ((Outbound.Send) outbound).serverMsg();
    }

    List<GamePlayerState> playersAt(long nowMillis) {
        return ((ServerMsg.GameMoveState) message(statesAt(nowMillis).getFirst())).players();
    }
}
