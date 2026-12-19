package networkgame.client.screen.lobby.model;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import networkgame.protocol.Direction;
import networkgame.protocol.PlayerInfo;

/**
 * 로비에 그릴 플레이어 상태. EDT에서만 읽고 바꾼다. 네트워크 스레드는 {@code invokeLater}로 넘겨서 바꾼다.
 */
public final class LobbyState {

    // playerId → Player. 목록을 들어온 순서대로 돌려주려고 LinkedHashMap을 쓴다.
    private final Map<Integer, Player> players = new LinkedHashMap<>();

    // WELCOME을 받기 전에는 null입니다.
    private Integer localPlayerId;

    // READY_STATE를 받기 전에는 null이다.
    private Integer hostId;

    // 서버의 시작 조건과 같은 값이다. 버튼 활성에만 쓰고, 시작 판정은 서버가 한다.
    private static final int MIN_PLAYERS_TO_START = 2;

    // 다른 플레이어의 MOVED가 이만큼 끊기면 멈춘 것으로 본다. 서버 tick(33ms) 세 번 정도이다.
    static final long REMOTE_IDLE_MILLS = 100;

    private final Map<Integer, Long> lastMovedMillisByPlayerId = new HashMap<>();

    public void welcome(int localPlayerId, List<PlayerInfo> playerInfos) {
        this.localPlayerId = localPlayerId;
        resetPlayers(playerInfos);
    }

    /** 서버의 로비 명단과 위치로 화면 상태를 다시 채운다. */
    public void resetPlayers(List<PlayerInfo> playerInfos) {
        players.clear();
        lastMovedMillisByPlayerId.clear();
        for (PlayerInfo playerInfo : playerInfos) {
            save(Player.from(playerInfo));
        }
    }

    /**
     * 플레이어를 새 좌표와 방향으로 옮긴다. 이름과 캐릭터는 그대로 둔다.
     * 목록에 없는 {@code playerId}면 아무것도 하지 않는다.
     */
    void moveTo(int playerId, double x, double y, Direction direction) {
        players.computeIfPresent(playerId, (id, player) -> player.moveTo(x, y, direction));
    }

    public void moveRemote(int playerId, double x, double y, Direction direction, long nowMillis) {
        if (!players.containsKey(playerId)) {
            return;
        }

        moveTo(playerId, x, y, direction);
        lastMovedMillisByPlayerId.put(playerId, nowMillis);
    }

    /**
     * 플레이어를 넣는다. 같은 플레이어 ID가 이미 있으면 덮어쓰고, 목록 순서는 처음 들어온 자리를 유지한다.
     */
    public void save(Player player) {
        players.put(player.playerId(), player);
    }

    /** READY_STATE의 목록에 있는 플레이어만 준비로 표시하고, 목록에 없는 플레이어는 준비를 푼다. */
    public void updateReady(List<Integer> readyIds) {
        players.replaceAll((playerId, player) -> player.withReady(readyIds.contains(playerId)));
    }

    public void changeHost(int hostId) {
        this.hostId = hostId;
    }

    /** 내가 방장이면 {@code true}. WELCOME이나 READY_STATE를 받기 전이면 {@code false} */
    public boolean isLocalHost() {
        return localPlayerId != null && localPlayerId.equals(hostId);
    }

    /** 2명 이상이 모두 준비했으면 {@code true}. 방장은 서버가 늘 준비 목록에 넣어 보낸다. */
    public boolean canEnableStartButton() {
        return players.size() >= MIN_PLAYERS_TO_START
                && players.values().stream().allMatch(Player::ready);
    }

    /** 플레이어 한 명을 목록에서 뺀다. 목록에 없는 {@code playerId}면 아무것도 하지 않는다. */
    public void removeByPlayerId(int playerId) {
        players.remove(playerId);
        lastMovedMillisByPlayerId.remove(playerId);
    }

    /**
     * 내 플레이어를 찾는다.
     *
     * @return 내 플레이어. WELCOME을 받기 전이면 {@code null}
     */
    public Player findLocalPlayer() {
        return localPlayerId == null ? null : players.get(localPlayerId);
    }

    public int localPlayerId() {
        if (localPlayerId == null) {
            throw new IllegalStateException("WELCOME을 받기 전에는 내 플레이어 ID가 없습니다.");
        }
        return localPlayerId;
    }

    /**
     * 플레이어 한 명을 찾는다.
     *
     * @return {@code playerId}를 가진 플레이어. 목록에 없으면 {@code null}
     */
    Player findByPlayerId(int playerId) {
        return players.get(playerId);
    }

    /**
     * 전체 플레이어를 찾는다.
     *
     * @return 지금 목록을 복사한 리스트. 고칠 수 없고, 나중에 상태가 바뀌어도 달라지지 않는다
     */
    public List<Player> findAll() {
        return List.copyOf(players.values());
    }

    public void stopIdleRemotePlayers(long nowMillis) {
        List<Integer> idlePlayerIds = lastMovedMillisByPlayerId.entrySet().stream()
                .filter(entry -> nowMillis - entry.getValue() >= REMOTE_IDLE_MILLS)
                .map(Map.Entry::getKey)
                .toList();

        for (Integer idlePlayerId : idlePlayerIds) {
            players.computeIfPresent(idlePlayerId, (id, player) -> player.stop());
            lastMovedMillisByPlayerId.remove(idlePlayerId);
        }
    }
}
