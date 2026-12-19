package networkgame.server;

import java.util.List;
import java.util.random.RandomGenerator;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.PlayerInfo;
import networkgame.server.game.GameManager;
import networkgame.server.game.GamePhase;
import networkgame.server.game.MatchRunner;
import networkgame.server.lobby.Lobby;
import networkgame.server.session.Heartbeat;
import networkgame.server.session.Outbound;
import networkgame.server.session.SessionManager;
import networkgame.server.session.SessionManager.Event;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 한 스레드에서 이벤트와 경기 단계를 순서대로 처리하고 반환된 메시지를 즉시 전달한다. */
public final class DispatcherLoop implements Runnable {
    private static final Logger log = LoggerFactory.getLogger(DispatcherLoop.class);
    private static final long TICK_MILLIS = 33;

    private final SessionManager sessionManager;
    private final Lobby lobby = new Lobby();
    private final Heartbeat heartbeat = new Heartbeat();
    private final GameManager gameManager;
    private final MatchRunner matchRunner;

    DispatcherLoop(SessionManager sessionManager) {
        this(sessionManager, RandomGenerator.getDefault());
    }

    DispatcherLoop(SessionManager sessionManager, RandomGenerator random) {
        this.sessionManager = sessionManager;
        this.gameManager = new GameManager(random);
        this.matchRunner = new MatchRunner(gameManager, lobby.joinedPlayers());
    }

    @Override
    public void run() {
        try {
            while (!Thread.currentThread().isInterrupted()) {
                tick(System.nanoTime() / 1_000_000);
                Thread.sleep(TICK_MILLIS);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (RuntimeException e) {
            log.error("서버 요청 처리 중단", e);
            throw e;
        }
    }

    void tick(long nowMillis) {
        handleMatchTransition(matchRunner.cancelTimedOutLoading(nowMillis));
        matchRunner.updateCurrentGame(nowMillis);
        processPendingEvents(nowMillis);
        handleMatchTransition(matchRunner.startLoadedGame(nowMillis));
        disconnectTimedOut(nowMillis);
        deliver(matchRunner.finishIfReady(nowMillis));
        handleMatchTransition(matchRunner.advanceAfterResultIfDue(nowMillis));
        deliver(matchRunner.gameStatesIfDue(nowMillis));
        deliver(heartbeat.pingIfDue(nowMillis));
    }

    private void deliver(List<Outbound> messages) {
        messages.forEach(sessionManager::deliver);
    }

    /** 로딩 취소나 결과 표시 종료로 로비에 돌아오면 전환 알림 뒤에 준비 목록을 보낸다. */
    private void handleMatchTransition(List<Outbound> messages) {
        deliver(messages);
        if (!messages.isEmpty() && gameManager.phase() == GamePhase.LOBBY) {
            deliver(lobby.resetReadyState());
        }
    }

    private void disconnectTimedOut(long nowMillis) {
        for (long sessionId : heartbeat.timedOutSessionIds(nowMillis)) {
            log.warn("응답 시간 초과 sessionId={}", sessionId);
            deliver(List.of(new Outbound.Close(sessionId)));
            leave(sessionId);
        }
    }

    private void processPendingEvents(long nowMillis) {
        Event event;
        while ((event = sessionManager.pollEvent()) != null) {
            switch (event) {
                case Event.Received(long sessionId, ClientMsg message) ->
                    processClientMessage(sessionId, message, nowMillis);
                case Event.Leave(long sessionId) -> leave(sessionId);
            }
        }
        deliverLobbyMovementNotifications("TICK_END");
    }

    private void deliverLobbyMovementNotifications(String trigger) {
        List<Outbound> notifications = lobby.takeMovementNotifications();
        if (notifications.isEmpty()) return;
        log.trace("이동 변경분 처리 trigger={} playerCount={}", trigger, notifications.size());
        deliver(notifications);
    }

    private void leave(long sessionId) {
        heartbeat.forget(sessionId);
        sessionManager.remove(sessionId);
        PlayerInfo departed = lobby.player(sessionId);
        deliver(lobby.leave(sessionId));
        if (departed != null) {
            List<Outbound> cancelled = matchRunner.participantLeft(sessionId, departed.id());
            deliver(cancelled);
            deliver(cancelled.isEmpty() ? lobby.readyState() : lobby.resetReadyState());
        }
    }

    private boolean shouldIgnoreMessagesFrom(long sessionId) {
        return lobby.wasRejected(sessionId) || !sessionManager.contains(sessionId);
    }

    private void processClientMessage(long sessionId, ClientMsg message, long nowMillis) {
        if (shouldIgnoreMessagesFrom(sessionId)) {
            return;
        }
        if (!gameManager.acceptsClientMessage(message)) {
            if (message instanceof ClientMsg.Join) {
                deliver(lobby.rejectDuringGame(sessionId));
            } else if (message instanceof ClientMsg.Move) {
                log.trace("MOVE 무시 sessionId={} reason=PHASE_NOT_LOBBY phase={}", sessionId, gameManager.phase());
            } else if (message instanceof ClientMsg.StartRequest) {
                log.debug("게임 시작 무시 sessionId={} reason=PHASE_NOT_LOBBY phase={}", sessionId, gameManager.phase());
            } else if (message instanceof ClientMsg.TrainCount) {
                log.debug("열차 답안 무시 sessionId={} reason=PHASE_NOT_PLAYING phase={}", sessionId, gameManager.phase());
            }
            return;
        }
        switch (message) {
            case ClientMsg.Join join -> {
                List<Outbound> messages = lobby.join(sessionId, join);
                if (!messages.isEmpty() && !lobby.wasRejected(sessionId)) {
                    heartbeat.watch(sessionId, nowMillis);
                }
                deliver(messages);
            }
            case ClientMsg.Move move -> lobby.move(sessionId, move);
            case ClientMsg.GameMoveInput input -> matchRunner.forwardMoveInputToGame(sessionId, input);
            case ClientMsg.TrainCount(int count) -> matchRunner.forwardTrainCount(sessionId, count);
            case ClientMsg.StartRequest ignored -> tryStartGame(sessionId, nowMillis);
            case ClientMsg.Ready ready -> deliver(lobby.changeReady(sessionId, ready.ready()));
            case ClientMsg.Chat ignored -> {}
            case ClientMsg.LoadComplete loaded -> gameManager.completeLoading(sessionId, loaded.loadingId());
            case ClientMsg.Pong ignored -> heartbeat.recordPong(sessionId, nowMillis);
        }
    }

    private void tryStartGame(long sessionId, long nowMillis) {
        List<Outbound> load =
                lobby.canRequestStart(sessionId) ? matchRunner.tryStartGame(sessionId, nowMillis) : List.of();
        if (!load.isEmpty()) {
            // 같은 주기의 마지막 로비 이동은 화면이 바뀌기 전에 먼저 전달한다.
            deliverLobbyMovementNotifications("BEFORE_LOAD_GAME");
            deliver(load);
        }
    }
}
