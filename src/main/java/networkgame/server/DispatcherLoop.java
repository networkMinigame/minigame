package networkgame.server;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.random.RandomGenerator;
import networkgame.game.MiniGame;
import networkgame.game.dodge.DodgeMatch;
import networkgame.game.dodge.DogCharge;
import networkgame.game.train.TrainMatch;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.DogState;
import networkgame.protocol.GamePlayerState;
import networkgame.protocol.GameStanding;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.PlayerInfo;
import networkgame.protocol.RejectReason;
import networkgame.protocol.ServerMsg;
import networkgame.server.game.GameManager;
import networkgame.server.game.GamePhase;
import networkgame.server.lobby.LobbyHostAndReady;
import networkgame.server.lobby.PlayerManager;
import networkgame.server.session.Outbound;
import networkgame.server.session.SessionManager;
import networkgame.server.session.SessionManager.Event;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 한 스레드에서 로비 요청을 처리하고 세션별 응답을 보낸다. */
public final class DispatcherLoop implements Runnable {
    private static final Logger log = LoggerFactory.getLogger(DispatcherLoop.class);
    private static final long TICK_MILLIS = 33;
    private static final long GAME_STATE_SEND_INTERVAL_MILLIS = 33;
    private static final long PING_INTERVAL_MILLIS = 3_000;
    private static final long RESPONSE_TIMEOUT_MILLIS = 10_000;

    private final PlayerManager playerManager = new PlayerManager();
    private final SessionManager sessionManager;
    private Long lastPingMillis;
    private final GameManager gameManager;
    private Long lastGameStateSentMillis;
    private Long lastGameUpdateMillis;
    private final LobbyHostAndReady hostAndReady = new LobbyHostAndReady();
    private final Set<Long> rejectedSessions = new HashSet<>();
    // DispatcherLoop 스레드만 접근한다. JOIN 시각을 첫 응답 대기의 기준으로 사용한다.
    private final Map<Long, Long> lastResponseMillisBySession = new HashMap<>();

    /** 서버와 연결 목록을 공유하는 요청 처리 루프를 구성한다. */
    DispatcherLoop(SessionManager sessionManager) {
        this(sessionManager, RandomGenerator.getDefault());
    }

    /** 테스트에서 경기 종류를 고정할 수 있게 무작위 생성기만 받는다. GameManager는 밖에 공유되지 않게 여기서 만든다. */
    DispatcherLoop(SessionManager sessionManager, RandomGenerator random) {
        this.sessionManager = sessionManager;
        this.gameManager = new GameManager(random);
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
        deliver(cancelTimedOutLoading(nowMillis));
        updateCurrentGame(nowMillis);
        processPendingEvents(nowMillis);
        deliver(startLoadedGame(nowMillis));
        disconnectTimedOut(nowMillis);
        gameManager
                .finishDodgeRoundIfReady(playerManager.sessionIds().isEmpty(), nowMillis)
                .ifPresent(match -> {
                    deliver(gameMoveState(match));
                    deliver(List.of(dodgeResult(match)));
                });
        deliver(advanceAfterResultIfDue(nowMillis));
        deliver(gameStatesIfDue(nowMillis));
        deliver(pingIfDue(nowMillis));
    }

    /** 반환받은 즉시 보낸다. 받는 사람은 만들 때 정했으므로 이후 입장·퇴장의 영향을 받지 않는다. */
    private void deliver(List<Outbound> outbounds) {
        for (Outbound outbound : outbounds) {
            sessionManager.deliver(outbound);
        }
    }

    private Outbound toJoinedPlayers(ServerMsg message) {
        return new Outbound.Send(playerManager.sessionIds(), message);
    }

    private List<Outbound> advanceAfterResultIfDue(long nowMillis) {
        if (!gameManager.hasResultDisplayEnded(nowMillis)) {
            return List.of();
        }
        return switch (gameManager.advanceAfterResult(playerManager.players(), playerManager.sessionIds(), nowMillis)) {
            case GameManager.LoadNextGame next -> List.of(toJoinedPlayers(next.message()));
            case GameManager.ReturnToLobby returned -> returnJoinedPlayersToLobby(returned.message());
        };
    }

    private List<Outbound> returnJoinedPlayersToLobby(ServerMsg.LobbyReturned returned) {
        List<Outbound> outbounds = new ArrayList<>();
        outbounds.add(toJoinedPlayers(returned));
        hostAndReady.resetGuestsToNotReady();
        outbounds.addAll(readyState());
        return outbounds;
    }

    /** 경기 시작 후 첫 주기를 기준으로 33ms마다 상태를 전송한다. 밀린 전송을 몰아서 보내지 않는다. */
    private List<Outbound> gameStatesIfDue(long nowMillis) {
        MiniGame game = gameManager.playingGame();
        if (game == null) {
            lastGameStateSentMillis = null;
            return List.of();
        }
        if (lastGameStateSentMillis == null) {
            lastGameStateSentMillis = nowMillis;
            return List.of();
        }
        if (!hasGameStateIntervalElapsed(nowMillis)) {
            return List.of();
        }

        lastGameStateSentMillis = nowMillis;
        List<Outbound> outbounds = new ArrayList<>(gameMoveState(game));
        if (game instanceof DodgeMatch dodgeMatch) {
            outbounds.add(dogWaveState(dodgeMatch));
        }
        return outbounds;
    }

    private Outbound dogWaveState(DodgeMatch match) {
        List<DogState> dogs =
                match.dogCharges().stream().map(DispatcherLoop::dogStateOf).toList();
        log.trace("강아지 웨이브 상태 전송 dogCount={}", dogs.size());
        return toJoinedPlayers(new ServerMsg.DogWaveState(dogs));
    }

    private static DogState dogStateOf(DogCharge dog) {
        DogState.Phase phase = switch (dog.phase()) {
            case WARNING -> DogState.Phase.WARNING;
            case CHARGING -> DogState.Phase.CHARGING;
        };
        return new DogState(
                dog.id(),
                dog.direction(),
                dog.lane(),
                phase,
                dog.position().x(),
                dog.position().y());
    }

    private boolean hasGameStateIntervalElapsed(long nowMillis) {
        return nowMillis - lastGameStateSentMillis >= GAME_STATE_SEND_INTERVAL_MILLIS;
    }

    private List<Outbound> gameMoveState(MiniGame game) {
        List<GamePlayerState> playerMoveStates = joinedPlayerMoveStates(game);
        if (playerMoveStates.isEmpty()) {
            return List.of();
        }
        log.trace("경기 이동 상태 전송 playerCount={}", playerMoveStates.size());
        return List.of(toJoinedPlayers(new ServerMsg.GameMoveState(playerMoveStates)));
    }

    /** 연결된 참가자에게 동일한 순위 메시지를 전달한다. */
    private Outbound dodgeResult(DodgeMatch match) {
        ServerMsg.GameResult result = new ServerMsg.GameResult(MiniGameType.DODGE, match.standings());
        return new Outbound.Send(resultRecipientSessionIds(result.standings()), result);
    }

    private List<Long> resultRecipientSessionIds(List<GameStanding> standings) {
        Set<Integer> participantIds = resultParticipantIds(standings);
        return playerManager.sessionIds().stream()
                .filter(sessionId -> participantIds.contains(
                        playerManager.findBySessionId(sessionId).id()))
                .toList();
    }

    private static Set<Integer> resultParticipantIds(List<GameStanding> standings) {
        Set<Integer> participantIds = new HashSet<>();
        for (GameStanding standing : standings) {
            participantIds.add(standing.playerId());
        }
        return participantIds;
    }

    private List<GamePlayerState> joinedPlayerMoveStates(MiniGame game) {
        Set<Integer> joinedPlayerIds = new HashSet<>();
        for (PlayerInfo player : playerManager.players()) {
            joinedPlayerIds.add(player.id());
        }
        return game.playerMoveStates().stream()
                .filter(player -> joinedPlayerIds.contains(player.id()))
                .toList();
    }

    /** 새 입력을 지난 시간에 소급 적용하지 않도록 큐 처리 전에 직전 입력으로 갱신한다. */
    private void updateCurrentGame(long nowMillis) {
        if (gameManager.phase() != GamePhase.PLAYING) {
            lastGameUpdateMillis = null;
            return;
        }
        MiniGame currentGame = gameManager.currentGame();
        if (currentGame == null) {
            lastGameUpdateMillis = null;
            return;
        }
        if (lastGameUpdateMillis == null) {
            lastGameUpdateMillis = nowMillis;
            return;
        }
        long elapsedMillis = nowMillis - lastGameUpdateMillis;
        if (elapsedMillis <= 0) {
            return;
        }
        lastGameUpdateMillis = nowMillis;
        currentGame.updateGame(elapsedMillis);
    }

    /** 응답 이후 10초가 지난 연결을 닫고 퇴장시킨다. 뒤늦은 LEAVE는 기존 퇴장 처리에서 무시한다. */
    private void disconnectTimedOut(long nowMillis) {
        for (long sessionId : List.copyOf(lastResponseMillisBySession.keySet())) {
            long lastResponse = lastResponseMillisBySession.get(sessionId);
            if (nowMillis - lastResponse >= RESPONSE_TIMEOUT_MILLIS) {
                log.warn("응답 시간 초과 sessionId={}", sessionId);
                deliver(List.of(new Outbound.Close(sessionId)));
                deliver(leave(sessionId));
            }
        }
    }

    /** 첫 주기를 기준으로 3초마다 입장자에게 PING을 보낸다. 지연된 주기를 몰아서 보내지 않는다. */
    private List<Outbound> pingIfDue(long nowMillis) {
        if (lastPingMillis == null) {
            lastPingMillis = nowMillis;
            return List.of();
        }
        if (nowMillis - lastPingMillis < PING_INTERVAL_MILLIS) {
            return List.of();
        }

        lastPingMillis = nowMillis;
        return List.of(toJoinedPlayers(new ServerMsg.Ping(nowMillis)));
    }

    /** 수신 큐가 빌 때까지 메시지와 연결 종료 이벤트를 등록된 순서대로 처리한다. */
    private void processPendingEvents(long nowMillis) {
        Event event;
        while ((event = sessionManager.pollEvent()) != null) {
            switch (event) {
                case Event.Received(long sessionId, ClientMsg message) ->
                    deliver(processClientMessage(sessionId, message, nowMillis));
                case Event.Leave(long sessionId) -> deliver(leave(sessionId));
            }
        }
        deliver(moved());
    }

    /**
     * 퇴장한 연결과 플레이어를 제거하고 남은 입장자에게 LEFT를 보낸다.
     * 이미 처리했거나 JOIN하지 않은 연결의 종료에는 알림을 보내지 않는다.
     */
    private List<Outbound> leave(long sessionId) {
        rejectedSessions.remove(sessionId);
        lastResponseMillisBySession.remove(sessionId);
        PlayerInfo departed = playerManager.remove(sessionId);
        sessionManager.remove(sessionId);
        if (departed == null) {
            return List.of();
        }

        handleGameDeparture(departed.id());
        log.info("로비 퇴장 sessionId={} playerId={}", sessionId, departed.id());
        List<Outbound> outbounds = new ArrayList<>();
        outbounds.add(toJoinedPlayers(new ServerMsg.Left(departed.id())));
        hostAndReady.leave(departed.id());
        gameManager
                .cancelLoadingIfParticipantLeft(sessionId)
                .ifPresent(cancelled -> outbounds.addAll(returnToLobby(cancelled)));
        outbounds.addAll(readyState());
        return outbounds;
    }

    private List<Outbound> cancelTimedOutLoading(long nowMillis) {
        List<Outbound> outbounds = new ArrayList<>();
        gameManager.cancelLoadingIfTimedOut(nowMillis).ifPresent(cancelled -> {
            outbounds.addAll(returnToLobby(cancelled));
            outbounds.addAll(readyState());
        });
        return outbounds;
    }

    /** 로딩 취소를 알리고, 방장을 뺀 참가자를 준비하지 않은 상태로 되돌린다. */
    private List<Outbound> returnToLobby(ServerMsg.LoadingCancelled cancelled) {
        Outbound notice = toJoinedPlayers(cancelled);
        hostAndReady.resetGuestsToNotReady();
        return List.of(notice);
    }

    /** 준비 상태가 바뀐 참가자가 있으면 로비 전원에게 알린다. */
    private List<Outbound> changeReady(long sessionId, boolean ready) {
        PlayerInfo player = playerManager.findBySessionId(sessionId);
        if (player == null) {
            return List.of();
        }
        if (readyChanged(player, ready)) {
            return readyState();
        }
        return List.of();
    }

    /** 준비 상태를 바꾸고 실제로 바뀌었는지 돌려준다. 방장의 요청이거나 이미 같은 상태면 {@code false} */
    private boolean readyChanged(PlayerInfo player, boolean ready) {
        return hostAndReady.tryChangeGuestReady(player.id(), ready);
    }

    /** 현재 방장과 준비 목록을 입장자 전원에게 보낸다. 입장자가 없으면 보내지 않는다. */
    private List<Outbound> readyState() {
        return hostAndReady.hostId().stream()
                .mapToObj(hostId ->
                        toJoinedPlayers(new ServerMsg.ReadyState(hostId, hostAndReady.readyOrHostIdsInEntryOrder())))
                .toList();
    }

    private List<Outbound> processClientMessage(long sessionId, ClientMsg message, long nowMillis) {
        if (rejectedSessions.contains(sessionId) || !sessionManager.contains(sessionId)) {
            return List.of();
        }
        if (canProcess(message)) {
            return dispatchClientMessage(sessionId, message, nowMillis);
        }
        if (message instanceof ClientMsg.StartRequest) {
            log.debug("게임 시작 무시 sessionId={} reason=PHASE_NOT_LOBBY phase={}", sessionId, gameManager.phase());
            return List.of();
        }
        if (!isJoinMessage(message)) {
            return List.of();
        }
        if (hasJoined(sessionId)) {
            return List.of();
        }

        rejectedSessions.add(sessionId);
        return List.of(new Outbound.Reject(sessionId, RejectReason.GAME_STARTED));
    }

    private boolean canProcess(ClientMsg message) {
        return gameManager.acceptsClientMessage(message);
    }

    private boolean isJoinMessage(ClientMsg message) {
        return message instanceof ClientMsg.Join;
    }

    private boolean hasJoined(long sessionId) {
        return playerManager.sessionIds().contains(sessionId);
    }

    private List<Outbound> dispatchClientMessage(long sessionId, ClientMsg message, long nowMillis) {
        return switch (message) {
            case ClientMsg.Join join -> join(sessionId, join, nowMillis);
            case ClientMsg.Move move -> {
                playerManager.move(sessionId, move.x(), move.y(), move.direction());
                yield List.of();
            }
            case ClientMsg.GameMoveInput gameMoveInput -> {
                forwardMoveInputToGame(sessionId, gameMoveInput);
                yield List.of();
            }
            case ClientMsg.StartRequest ignored -> tryStartGame(sessionId, nowMillis);
            case ClientMsg.Ready ready -> changeReady(sessionId, ready.ready());
            case ClientMsg.Chat ignored -> List.of();
            case ClientMsg.LoadComplete loadComplete -> {
                gameManager.completeLoading(sessionId, loadComplete.loadingId());
                yield List.of();
            }
            case ClientMsg.Pong ignored -> {
                recordPong(sessionId, nowMillis);
                yield List.of();
            }
        };
    }

    private void forwardMoveInputToGame(long sessionId, ClientMsg.GameMoveInput gameMoveInput) {
        PlayerInfo player = playerManager.findBySessionId(sessionId);
        if (player == null) {
            log.debug("경기 이동 입력 무시 sessionId={} reason=NOT_JOINED", sessionId);
            return;
        }
        MiniGame currentGame = gameManager.currentGame();
        if (currentGame == null) {
            log.debug("경기 이동 입력 무시 sessionId={} reason=NO_CURRENT_GAME", sessionId);
            return;
        }
        currentGame.setPressedDirections(player.id(), gameMoveInput.pressedDirections());
        log.trace(
                "경기 이동 입력 적용 sessionId={} playerId={} directions={}",
                sessionId,
                player.id(),
                gameMoveInput.pressedDirections());
    }

    /** 돌진 피하기 경기에서 확정한 결과를 반환한다. */
    Optional<DodgeMatch.Outcome> dodgeOutcome() {
        if (gameManager.currentGame() instanceof DodgeMatch dodgeMatch) {
            return dodgeMatch.outcome();
        }
        return Optional.empty();
    }

    /** 진행 중인 돌진 피하기의 탈락 기록을 반환한다. 해당 경기가 없으면 비어 있다. */
    Map<Integer, Long> eliminationTimesOfPlayingDodge() {
        return gameManager.playingGame() instanceof DodgeMatch playing ? playing.eliminationTimes() : Map.of();
    }

    private void handleGameDeparture(int playerId) {
        MiniGame currentGame = gameManager.currentGame();
        if (gameManager.playingGame() instanceof DodgeMatch playingDodge) {
            playingDodge.eliminateDepartingParticipant(playerId);
        } else if (currentGame instanceof DodgeMatch dodgeMatch) {
            if (gameManager.phase() == GamePhase.LOADING) {
                dodgeMatch.removeParticipant(playerId);
            }
        } else if (currentGame != null) {
            currentGame.setPressedDirections(playerId, Set.of());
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
    private List<Outbound> join(long sessionId, ClientMsg.Join message, long nowMillis) {
        if (playerManager.sessionIds().contains(sessionId)) {
            return List.of();
        }
        RejectReason reason = playerManager.rejectionReason(message.name());
        if (reason != null) {
            rejectedSessions.add(sessionId);
            return List.of(new Outbound.Reject(sessionId, reason));
        }
        PlayerInfo player = playerManager.register(sessionId, message.name());
        if (player == null) {
            return List.of();
        }

        log.info("로비 입장 sessionId={} playerId={}", sessionId, player.id());
        lastResponseMillisBySession.put(sessionId, nowMillis);
        List<Outbound> outbounds = new ArrayList<>();
        outbounds.add(Outbound.Send.to(sessionId, new ServerMsg.Welcome(player.id(), playerManager.players())));
        outbounds.add(new Outbound.Send(otherSessionIds(sessionId), new ServerMsg.Joined(player)));
        hostAndReady.joinNotReady(player.id());
        outbounds.addAll(readyState());
        return outbounds;
    }

    private List<Long> otherSessionIds(long sessionId) {
        return playerManager.sessionIds().stream()
                .filter(recipient -> recipient != sessionId)
                .toList();
    }

    /** 시작 요청을 승인하면 경기 명단을 만들고 참가자에게 LOAD_GAME을 보낸다. 직전에 승인한 이동을 먼저 보낸다. */
    private List<Outbound> tryStartGame(long sessionId, long nowMillis) {
        PlayerInfo requester = playerManager.findBySessionId(sessionId);
        if (requester == null) {
            log.info("게임 시작 거절 sessionId={} reason=NOT_JOINED", sessionId);
            return List.of();
        }
        LobbyHostAndReady.StartCheck check = hostAndReady.checkStartRequestFrom(requester.id());
        if (check != LobbyHostAndReady.StartCheck.ALLOWED) {
            log.info("게임 시작 거절 sessionId={} playerId={} reason={}", sessionId, requester.id(), check);
            return List.of();
        }
        List<Outbound> outbounds = new ArrayList<>();
        gameManager
                .tryStartGame(sessionId, playerManager.players(), playerManager.sessionIds(), nowMillis)
                .ifPresent(loadGame -> {
                    outbounds.addAll(moved());
                    outbounds.add(toJoinedPlayers(loadGame));
                });
        return outbounds;
    }

    /** 전원 준비와 최소 로딩 시간을 채운 tick에 START를 보낸다. 그 직전에 참가자가 빠졌으면 START 없이 취소한다. */
    private List<Outbound> startLoadedGame(long nowMillis) {
        List<Outbound> outbounds = new ArrayList<>(cancelLoadingIfParticipantMissing(nowMillis));
        gameManager.startLoadedGame(nowMillis).ifPresent(start -> {
            lastGameUpdateMillis = nowMillis;
            outbounds.addAll(startMessages(start));
        });
        return outbounds;
    }

    private List<Outbound> startMessages(ServerMsg.Start start) {
        log.info("로딩 완료 START 전송");
        List<Outbound> outbounds = new ArrayList<>();
        outbounds.add(toJoinedPlayers(start));
        // 로딩 중에는 로딩 화면이 메시지를 받으므로 경기 화면에 줄 승객 배치는 START 뒤에 보낸다.
        if (gameManager.playingGame() instanceof TrainMatch trainMatch) {
            outbounds.add(trainPassengers(trainMatch));
        }
        return outbounds;
    }

    private Outbound trainPassengers(TrainMatch match) {
        ServerMsg.TrainPassengers trainPassengers = new ServerMsg.TrainPassengers(match.playerPassengers());
        log.info(
                "열차 승객 배치 전송 participants={} passengerCount={}",
                trainPassengers.players().size(),
                match.passengerCount());
        return toJoinedPlayers(trainPassengers);
    }

    private List<Outbound> cancelLoadingIfParticipantMissing(long nowMillis) {
        Optional<ServerMsg.LoadingCancelled> cancelled =
                gameManager.cancelLoadingIfParticipantMissing(nowMillis, playerManager.sessionIds());
        if (cancelled.isEmpty()) {
            return List.of();
        }
        List<Outbound> outbounds = new ArrayList<>(returnToLobby(cancelled.get()));
        outbounds.addAll(readyState());
        return outbounds;
    }

    /** 이번 주기에 움직인 입장자의 위치를 본인을 뺀 입장자에게 보낸다. */
    private List<Outbound> moved() {
        List<Outbound> outbounds = new ArrayList<>();
        Map<Long, PlayerInfo> movedPlayerInfos = playerManager.movedPlayerInfos();
        for (long sessionId : movedPlayerInfos.keySet()) {
            PlayerInfo playerInfo = movedPlayerInfos.get(sessionId);
            ServerMsg.Moved moved =
                    new ServerMsg.Moved(playerInfo.id(), playerInfo.x(), playerInfo.y(), playerInfo.direction());
            outbounds.add(new Outbound.Send(otherSessionIds(sessionId), moved));
        }
        playerManager.clearMoved();
        return outbounds;
    }
}
