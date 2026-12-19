package networkgame.server.lobby;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.SequencedMap;
import java.util.Set;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.PlayerInfo;
import networkgame.protocol.RejectReason;
import networkgame.protocol.ServerMsg;
import networkgame.server.lobby.LobbyHostAndReady.ReadyChange;
import networkgame.server.session.Outbound;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 입장 순서와 준비 상태를 관리하고 세션별로 보낼 알림을 만든다. */
public final class Lobby {
    private static final Logger log = LoggerFactory.getLogger(Lobby.class);
    private final PlayerManager playerManager = new PlayerManager();
    private final LobbyHostAndReady hostAndReady = new LobbyHostAndReady();
    private final Set<Long> rejectedSessions = new HashSet<>();

    public List<Long> sessionIds() {
        return playerManager.sessionIds();
    }

    /** 입장 순서대로 조회하는 읽기 전용 뷰다. 퇴장과 이동도 바로 반영된다. */
    public SequencedMap<Long, PlayerInfo> joinedPlayers() {
        return playerManager.joinedPlayers();
    }

    public PlayerInfo player(long sessionId) {
        return playerManager.findBySessionId(sessionId);
    }

    public boolean wasRejected(long sessionId) {
        return rejectedSessions.contains(sessionId);
    }

    public List<Outbound> rejectDuringGame(long sessionId) {
        if (player(sessionId) != null) {
            return List.of();
        }
        return reject(sessionId, RejectReason.GAME_STARTED);
    }

    private List<Outbound> reject(long sessionId, RejectReason reason) {
        rejectedSessions.add(sessionId);
        return List.of(new Outbound.Reject(sessionId, reason));
    }

    /** 입장에 성공하면 본인에게 전체 목록을 보내고 기존 입장자에게 새 플레이어를 알린다. */
    public List<Outbound> join(long sessionId, ClientMsg.Join message) {
        if (player(sessionId) != null || wasRejected(sessionId)) {
            return List.of();
        }
        RejectReason reason = playerManager.rejectionReason(message.name());
        if (reason != null) {
            return reject(sessionId, reason);
        }
        PlayerInfo player = playerManager.register(sessionId, message.name());
        if (player == null) {
            return List.of();
        }

        log.info("로비 입장 sessionId={} playerId={} assignedCharacter={}", sessionId, player.id(), player.character());
        hostAndReady.joinNotReady(player.id());
        return joinMessages(sessionId, player);
    }

    private List<Outbound> joinMessages(long sessionId, PlayerInfo player) {
        List<Outbound> outbounds = new ArrayList<>();
        outbounds.add(Outbound.Send.to(sessionId, new ServerMsg.Welcome(player.id(), playerManager.players())));
        outbounds.add(new Outbound.Send(otherSessionIds(sessionId), new ServerMsg.Joined(player)));
        outbounds.addAll(readyState());
        return outbounds;
    }

    private List<Long> otherSessionIds(long sessionId) {
        return playerManager.sessionIds().stream()
                .filter(recipient -> recipient != sessionId)
                .toList();
    }

    public List<Outbound> leave(long sessionId) {
        rejectedSessions.remove(sessionId);
        PlayerInfo departed = playerManager.remove(sessionId);
        if (departed == null) {
            return List.of();
        }
        hostAndReady.leave(departed.id());
        log.info("로비 퇴장 sessionId={} playerId={}", sessionId, departed.id());
        return List.of(toJoinedPlayers(new ServerMsg.Left(departed.id())));
    }

    public boolean canRequestStart(long sessionId) {
        PlayerInfo requester = playerManager.findBySessionId(sessionId);
        if (requester == null) {
            log.info("게임 시작 거절 sessionId={} reason=NOT_JOINED", sessionId);
            return false;
        }
        LobbyHostAndReady.StartCheck check = hostAndReady.checkStartRequestFrom(requester.id());
        if (check != LobbyHostAndReady.StartCheck.ALLOWED) {
            log.info("게임 시작 거절 sessionId={} playerId={} reason={}", sessionId, requester.id(), check);
            return false;
        }
        return true;
    }

    public List<Outbound> resetReadyState() {
        hostAndReady.resetGuestsToNotReady();
        return readyState();
    }

    public void move(long sessionId, ClientMsg.Move move) {
        playerManager.move(sessionId, move.x(), move.y(), move.direction());
    }

    /** 준비 상태가 바뀐 참가자가 있으면 로비 전원에게 알린다. */
    public List<Outbound> changeReady(long sessionId, boolean ready) {
        ReadyChange change = applyReadyRequest(sessionId, ready);
        log.debug("준비 요청 sessionId={} ready={} result={}", sessionId, ready, change);

        List<Outbound> messages = change == ReadyChange.CHANGED ? readyState() : List.of();
        return messages;
    }

    private ReadyChange applyReadyRequest(long sessionId, boolean ready) {
        PlayerInfo player = playerManager.findBySessionId(sessionId);
        ReadyChange change =
                player == null ? ReadyChange.NOT_JOINED : hostAndReady.changeGuestReady(player.id(), ready);
        return change;
    }

    /** 현재 방장과 준비 목록을 입장자 전원에게 보낸다. 입장자가 없으면 보내지 않는다. */
    public List<Outbound> readyState() {
        return hostAndReady.hostId().stream()
                .mapToObj(hostId ->
                        toJoinedPlayers(new ServerMsg.ReadyState(hostId, hostAndReady.readyOrHostIdsInEntryOrder())))
                .toList();
    }

    private Outbound toJoinedPlayers(ServerMsg message) {
        return new Outbound.Send(playerManager.sessionIds(), message);
    }

    /** 이번 주기에 움직인 입장자의 위치를 본인을 뺀 입장자에게 보낸다. */
    public List<Outbound> moved() {
        List<Outbound> outbounds = new ArrayList<>();
        playerManager
                .movedPlayerInfos()
                .forEach((sessionId, player) -> outbounds.add(moveToOtherPlayers(sessionId, player)));
        playerManager.clearMoved();
        return outbounds;
    }

    private Outbound moveToOtherPlayers(long sessionId, PlayerInfo player) {
        ServerMsg.Moved message = new ServerMsg.Moved(player.id(), player.x(), player.y(), player.direction());
        return new Outbound.Send(otherSessionIds(sessionId), message);
    }
}
