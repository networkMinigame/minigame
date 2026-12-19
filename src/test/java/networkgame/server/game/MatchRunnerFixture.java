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
    final SequencedMap<Long, PlayerInfo> joined = new LinkedHashMap<>();
    final GameManager manager;
    final MatchRunner match;

    MatchRunnerFixture() {
        this(FixedIndexRandom.pickingDodge());
    }

    MatchRunnerFixture(FixedIndexRandom random) {
        manager = new GameManager(random);
        match = new MatchRunner(manager, joined);
    }

    static List<Long> recipients(Outbound outbound) {
        return ((Outbound.Send) outbound).sessionIds();
    }

    List<Long> sessions() {
        return List.copyOf(joined.keySet());
    }

    List<Outbound> load(int count) {
        for (int id = 0; id < count; id++) {
            joined.put(100L + id, new PlayerInfo(id, "참가자" + id, id, 836, 470, Direction.DOWN));
        }
        return match.tryStartGame(100, -LoadingTiming.MIN_LOADING_MILLIS);
    }

    void completeLoading(int count) {
        load(count);
        sessions().forEach(id -> manager.completeLoading(id, 1));
    }

    List<Outbound> start(int count) {
        completeLoading(count);
        return match.startLoadedGame(0);
    }

    List<Outbound> statesAt(long nowMillis) {
        match.updateCurrentGame(nowMillis);
        return match.gameStatesIfDue(nowMillis);
    }

    static ServerMsg message(Outbound outbound) {
        return ((Outbound.Send) outbound).message();
    }

    List<GamePlayerState> playersAt(long nowMillis) {
        return ((ServerMsg.GameMoveState) message(statesAt(nowMillis).getFirst())).players();
    }
}
