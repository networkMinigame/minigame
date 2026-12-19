package networkgame.server.lobby;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;

/** DispatcherLoop 스레드에서만 사용하므로 락을 두지 않는다. */
public final class LobbyHostAndReady {
    private static final int MIN_PLAYERS_TO_START = 2;

    private final Set<Integer> playerIdsInEntryOrder = new LinkedHashSet<>();
    private final Set<Integer> readyGuestIds = new LinkedHashSet<>();

    public enum StartCheck {
        ALLOWED,
        NOT_HOST,
        NOT_ENOUGH_PLAYERS,
        NOT_ALL_READY
    }

    public void joinNotReady(int playerId) {
        playerIdsInEntryOrder.add(playerId);
    }

    public void leave(int playerId) {
        playerIdsInEntryOrder.remove(playerId);
        readyGuestIds.remove(playerId);
    }

    enum ReadyChange {
        CHANGED,
        UNCHANGED,
        HOST,
        NOT_JOINED
    }

    ReadyChange changeGuestReady(int playerId, boolean ready) {
        if (!playerIdsInEntryOrder.contains(playerId)) return ReadyChange.NOT_JOINED;
        if (isHost(playerId)) return ReadyChange.HOST;
        boolean changed = ready ? readyGuestIds.add(playerId) : readyGuestIds.remove(playerId);
        return changed ? ReadyChange.CHANGED : ReadyChange.UNCHANGED;
    }

    public void resetGuestsToNotReady() {
        readyGuestIds.clear();
    }

    public OptionalInt hostId() {
        if (playerIdsInEntryOrder.isEmpty()) {
            return OptionalInt.empty();
        }
        return OptionalInt.of(playerIdsInEntryOrder.iterator().next());
    }

    boolean isReadyOrHost(int playerId) {
        return isHost(playerId) || readyGuestIds.contains(playerId);
    }

    List<Integer> playerIdsInEntryOrder() {
        return List.copyOf(playerIdsInEntryOrder);
    }

    public List<Integer> readyOrHostIdsInEntryOrder() {
        List<Integer> readyOrHostIds = new ArrayList<>();
        for (int playerId : playerIdsInEntryOrder) {
            if (isReadyOrHost(playerId)) {
                readyOrHostIds.add(playerId);
            }
        }
        return List.copyOf(readyOrHostIds);
    }

    public StartCheck checkStartRequestFrom(int requesterId) {
        if (!isHost(requesterId)) {
            return StartCheck.NOT_HOST;
        }
        if (!hasEnoughPlayers()) {
            return StartCheck.NOT_ENOUGH_PLAYERS;
        }
        if (!allReady()) {
            return StartCheck.NOT_ALL_READY;
        }
        return StartCheck.ALLOWED;
    }

    private boolean isHost(int playerId) {
        OptionalInt hostId = hostId();
        return hostId.isPresent() && hostId.getAsInt() == playerId;
    }

    private boolean hasEnoughPlayers() {
        return playerIdsInEntryOrder.size() >= MIN_PLAYERS_TO_START;
    }

    private boolean allReady() {
        return playerIdsInEntryOrder.stream().allMatch(this::isReadyOrHost);
    }
}
