package networkgame.server;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import networkgame.game.dodge.DodgeArena;
import networkgame.game.dodge.DodgeMatch;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.PlayerInfo;
import networkgame.protocol.RejectReason;
import networkgame.protocol.ServerMsg;
import networkgame.server.SessionManager.Event;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 한 스레드에서 로비 요청을 처리하고 세션별 응답을 보낸다. */
public final class DispatcherLoop implements Runnable {
    private static final Logger log = LoggerFactory.getLogger(DispatcherLoop.class);
    private static final long TICK_MILLIS = 33;
    private static final long PING_INTERVAL_MILLIS = 3_000;
    private static final long RESPONSE_TIMEOUT_MILLIS = 10_000;

    private final PlayerManager playerManager = new PlayerManager();
    private final SessionManager sessionManager;
    private Long lastPingMillis;
    private final GameProgress gameProgress = new GameProgress();
    private DodgeMatch dodgeMatch;
    private final Set<Long> rejectedSessions = new HashSet<>();
    // DispatcherLoop 스레드만 접근한다. JOIN 시각을 첫 응답 대기의 기준으로 사용한다.
    private final Map<Long, Long> lastResponseMillisBySession = new HashMap<>();

    /** 서버와 연결 목록을 공유하는 요청 처리 루프를 구성한다. */
    DispatcherLoop(SessionManager sessionManager) {
        this.sessionManager = sessionManager;
    }

    /**
     * 요청을 처리한 뒤 33ms를 기다리는 작업을 인터럽트될 때까지 반복한다.
     * DispatcherLoop 인스턴스당 하나의 스레드에서 실행한다.
     */
    @Override
    public void run() {
        try {
            while (!Thread.currentThread().isInterrupted()) {
                tick();
                Thread.sleep(TICK_MILLIS);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (RuntimeException e) {
            log.error("서버 요청 처리 중단", e);
            throw e;
        }
    }

    /** 서버 요청 처리의 한 주기를 실행한다. DispatcherLoop를 담당하는 스레드만 호출한다. */
    void tick() {
        tick(System.nanoTime() / 1_000_000);
    }

    /**
     * 전달받은 시각으로 이벤트 처리와 PING 전송 주기를 확인한다.
     *
     * @param nowMillis 단조 증가 시계의 밀리초 값. 테스트에서는 대기 없이 시각을 전달한다
     */
    void tick(long nowMillis) {
        processPendingEvents(nowMillis);
        disconnectTimedOut(nowMillis);
        cancelTimedOutLoading(nowMillis);
        sendPingIfDue(nowMillis);
    }

    /** 응답 이후 10초가 지난 연결을 닫고 퇴장시킨다. 뒤늦은 LEAVE는 기존 퇴장 처리에서 무시한다. */
    private void disconnectTimedOut(long nowMillis) {
        for (long sessionId : List.copyOf(lastResponseMillisBySession.keySet())) {
            long lastResponse = lastResponseMillisBySession.get(sessionId);
            if (nowMillis - lastResponse >= RESPONSE_TIMEOUT_MILLIS) {
                log.warn("응답 시간 초과 sessionId={}", sessionId);
                try {
                    sessionManager.closeSession(sessionId);
                } catch (RuntimeException error) {
                    log.warn("타임아웃 세션 종료 실패 sessionId={}", sessionId, error);
                } finally {
                    leave(sessionId);
                }
            }
        }
    }

    /** 첫 주기를 기준으로 3초마다 입장자에게 PING을 보낸다. 지연된 주기를 몰아서 보내지 않는다. */
    private void sendPingIfDue(long nowMillis) {
        if (lastPingMillis == null) {
            lastPingMillis = nowMillis;
            return;
        }
        if (nowMillis - lastPingMillis < PING_INTERVAL_MILLIS) {
            return;
        }

        lastPingMillis = nowMillis;
        ServerMsg.Ping ping = new ServerMsg.Ping(nowMillis);
        for (long sessionId : playerManager.sessionIds()) {
            sessionManager.send(sessionId, ping);
        }
    }

    /** 수신 큐가 빌 때까지 메시지와 연결 종료 이벤트를 등록된 순서대로 처리한다. */
    private void processPendingEvents(long nowMillis) {
        Event event;
        while ((event = sessionManager.pollEvent()) != null) {
            switch (event) {
                case Event.Received(long sessionId, ClientMsg message) ->
                    processClientMessage(sessionId, message, nowMillis);
                case Event.Leave(long sessionId) -> leave(sessionId);
            }
        }
        broadcastMoves();
    }

    /**
     * 퇴장한 연결과 플레이어를 제거하고 남은 입장자에게 LEFT를 보낸다.
     * 이미 처리했거나 JOIN하지 않은 연결의 종료에는 알림을 보내지 않는다.
     */
    private void leave(long sessionId) {
        rejectedSessions.remove(sessionId);
        lastResponseMillisBySession.remove(sessionId);
        PlayerInfo departed = playerManager.remove(sessionId);
        sessionManager.remove(sessionId);
        if (departed == null) {
            return;
        }

        log.info("로비 퇴장 sessionId={} playerId={}", sessionId, departed.id());
        ServerMsg.Left left = new ServerMsg.Left(departed.id());
        for (long recipient : playerManager.sessionIds()) {
            sessionManager.send(recipient, left);
        }
        cancelLoadingIfParticipantLeft(sessionId);
    }

    private void cancelTimedOutLoading(long nowMillis) {
        LoadingRound cancelledRound = gameProgress.cancelLoadingIfTimedOut(nowMillis);
        if (cancelledRound == null) {
            return;
        }
        cancelMatch(cancelledRound);
    }

    private void cancelLoadingIfParticipantLeft(long sessionId) {
        LoadingRound cancelledRound = gameProgress.cancelLoadingIfParticipantLeft(sessionId);
        if (cancelledRound == null) {
            return;
        }
        cancelMatch(cancelledRound);
    }

    private void cancelMatch(LoadingRound cancelledRound) {
        dodgeMatch = null;
        sendToJoinedPlayers(new ServerMsg.LoadingCancelled(cancelledRound.getLoadingId()));
    }

    private void processClientMessage(long sessionId, ClientMsg message, long nowMillis) {
        if (rejectedSessions.contains(sessionId) || !sessionManager.contains(sessionId)) {
            return;
        }
        if (canProcess(message)) {
            dispatchClientMessage(sessionId, message, nowMillis);
            return;
        }
        if (message instanceof ClientMsg.StartRequest) {
            log.debug("게임 시작 무시 sessionId={} reason=PHASE_NOT_LOBBY phase={}", sessionId, gameProgress.phase());
            return;
        }
        if (!isJoinMessage(message)) {
            return;
        }
        if (hasJoined(sessionId)) {
            return;
        }

        rejectedSessions.add(sessionId);
        sessionManager.reject(sessionId, RejectReason.GAME_STARTED);
    }

    private boolean canProcess(ClientMsg message) {
        return gameProgress.acceptsClientMessage(message);
    }

    private boolean isJoinMessage(ClientMsg message) {
        return message instanceof ClientMsg.Join;
    }

    private boolean hasJoined(long sessionId) {
        return playerManager.sessionIds().contains(sessionId);
    }

    private void dispatchClientMessage(long sessionId, ClientMsg message, long nowMillis) {
        switch (message) {
            case ClientMsg.Join join -> join(sessionId, join, nowMillis);
            case ClientMsg.Move move -> playerManager.move(sessionId, move.x(), move.y(), move.direction());
            case ClientMsg.StartRequest ignored -> tryStartGame(sessionId, nowMillis);
            case ClientMsg.Ready ignored -> {}
            case ClientMsg.Chat ignored -> {}
            case ClientMsg.LoadComplete loadComplete -> completeLoading(sessionId, loadComplete.loadingId());
            case ClientMsg.Pong ignored -> recordPong(sessionId, nowMillis);
        }
    }

    /**
     * 입장한 세션의 마지막 응답 시각을 서버의 현재 처리 시각으로 갱신한다.
     * PONG의 t는 PING 전송 시각이므로 응답 시각으로 사용하지 않는다.
     * 입장 전이거나 이미 퇴장한 세션의 PONG은 무시한다.
     */
    private void recordPong(long sessionId, long nowMillis) {
        lastResponseMillisBySession.replace(sessionId, nowMillis);
    }

    /**
     * 마지막 응답 시각을 반환한다. 아직 PONG이 없으면 JOIN 처리 시각이다.
     * DispatcherLoop 스레드에서 조회하며, 입장 기록이 없으면 null을 반환한다.
     */
    Long lastResponseMillis(long sessionId) {
        return lastResponseMillisBySession.get(sessionId);
    }

    /** 입장에 성공하면 본인에게 전체 목록을 보내고 기존 입장자에게 새 플레이어를 알린다. */
    private void join(long sessionId, ClientMsg.Join message, long nowMillis) {
        if (playerManager.sessionIds().contains(sessionId)) {
            return;
        }
        RejectReason reason = playerManager.rejectionReason(message.name());
        if (reason != null) {
            rejectedSessions.add(sessionId);
            sessionManager.reject(sessionId, reason);
            return;
        }
        PlayerInfo player = playerManager.register(sessionId, message.name());
        if (player == null) {
            return;
        }

        log.info("로비 입장 sessionId={} playerId={}", sessionId, player.id());
        lastResponseMillisBySession.put(sessionId, nowMillis);
        sessionManager.send(sessionId, new ServerMsg.Welcome(player.id(), playerManager.players()));
        var joined = new ServerMsg.Joined(player);
        for (long recipient : playerManager.sessionIds()) {
            if (recipient != sessionId) {
                sessionManager.send(recipient, joined);
            }
        }
    }

    /** 시작 요청을 승인하면 경기 명단을 만들고 참가자에게 LOAD_GAME을 보낸다. 직전에 승인한 이동을 먼저 보낸다. */
    private void tryStartGame(long sessionId, long nowMillis) {
        if (!hasJoined(sessionId)) {
            log.info("게임 시작 거절 sessionId={} reason=NOT_JOINED", sessionId);
            return;
        }
        List<PlayerInfo> participants = playerManager.players();
        if (!DodgeArena.canStartWith(participants.size())) {
            log.info(
                    "게임 시작 거절 sessionId={} reason=INVALID_PLAYER_COUNT playerCount={}", sessionId, participants.size());
            return;
        }
        LoadingRound round = gameProgress.startLoadingFromLobby(playerManager.sessionIds(), nowMillis);
        if (round == null) {
            return;
        }
        dodgeMatch = new DodgeMatch(participants);
        log.info("게임 시작 sessionId={} participants={}", sessionId, dodgeMatch.participants());
        broadcastMoves();
        sendToParticipants(round, new ServerMsg.LoadGame(round.getLoadingId()));
    }

    private void completeLoading(long sessionId, long loadingId) {
        boolean started = gameProgress.markReadyAndStartIfAllReady(sessionId, loadingId);
        if (!started) {
            return;
        }
        log.info("로딩 완료 START 전송 loadingId={}", loadingId);
        sendToJoinedPlayers(new ServerMsg.Start());
    }

    private void sendToParticipants(LoadingRound round, ServerMsg message) {
        for (long participantSessionId : round.getParticipantSessionIds()) {
            sessionManager.send(participantSessionId, message);
        }
    }

    private void sendToJoinedPlayers(ServerMsg message) {
        for (long joinedSessionId : playerManager.sessionIds()) {
            sessionManager.send(joinedSessionId, message);
        }
    }

    DodgeMatch currentMatch() {
        return dodgeMatch;
    }

    private void broadcastMoves() {
        Map<Long, PlayerInfo> movedPlayerInfos = playerManager.movedPlayerInfos();

        for (long sessionId : movedPlayerInfos.keySet()) {
            PlayerInfo playerInfo = movedPlayerInfos.get(sessionId);
            ServerMsg.Moved moved =
                    new ServerMsg.Moved(playerInfo.id(), playerInfo.x(), playerInfo.y(), playerInfo.direction());
            for (Long receiveSessionId : playerManager.sessionIds()) {
                if (receiveSessionId != sessionId) {
                    sessionManager.send(receiveSessionId, moved);
                }
            }
        }
        playerManager.clearMoved();
    }
}
