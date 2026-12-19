package networkgame.server;

import java.util.ArrayList;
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
import networkgame.protocol.ServerMsg;
import networkgame.server.game.GameManager;
import networkgame.server.game.GamePhase;
import networkgame.server.lobby.Lobby;
import networkgame.server.session.Heartbeat;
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

    private final Lobby lobby = new Lobby();
    private final SessionManager sessionManager;
    private final GameManager gameManager;
    private Long lastGameStateSentMillis;
    private Long lastGameUpdateMillis;
    private final Heartbeat heartbeat = new Heartbeat();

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
                .finishDodgeRoundIfReady(lobby.sessionIds().isEmpty(), nowMillis)
                .ifPresent(match -> {
                    deliver(gameMoveState(match));
                    deliver(List.of(dodgeResult(match)));
                });
        deliver(advanceAfterResultIfDue(nowMillis));
        deliver(gameStatesIfDue(nowMillis));
        deliver(heartbeat.pingIfDue(nowMillis));
    }

    /** 반환받은 즉시 보낸다. 받는 사람은 만들 때 정했으므로 이후 입장·퇴장의 영향을 받지 않는다. */
    private void deliver(List<Outbound> outbounds) {
        for (Outbound outbound : outbounds) {
            sessionManager.deliver(outbound);
        }
    }

    private Outbound toJoinedPlayers(ServerMsg message) {
        return new Outbound.Send(lobby.sessionIds(), message);
    }

    private List<Outbound> advanceAfterResultIfDue(long nowMillis) {
        if (!gameManager.hasResultDisplayEnded(nowMillis)) {
            return List.of();
        }
        return switch (gameManager.advanceAfterResult(lobby.players(), lobby.sessionIds(), nowMillis)) {
            case GameManager.LoadNextGame next -> List.of(toJoinedPlayers(next.message()));
            case GameManager.ReturnToLobby returned -> returnJoinedPlayersToLobby(returned.message());
        };
    }

    private List<Outbound> returnJoinedPlayersToLobby(ServerMsg.LobbyReturned returned) {
        List<Outbound> outbounds = new ArrayList<>();
        outbounds.add(toJoinedPlayers(returned));
        lobby.resetReady();
        outbounds.addAll(lobby.readyState());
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
        return lobby.sessionIds().stream()
                .filter(sessionId ->
                        participantIds.contains(lobby.player(sessionId).id()))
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
        for (PlayerInfo player : lobby.players()) {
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

    /** 응답이 끊긴 연결을 닫고 퇴장시킨다. 뒤늦은 LEAVE는 기존 퇴장 처리에서 무시한다. */
    private void disconnectTimedOut(long nowMillis) {
        for (long sessionId : heartbeat.timedOutSessionIds(nowMillis)) {
            log.warn("응답 시간 초과 sessionId={}", sessionId);
            deliver(List.of(new Outbound.Close(sessionId)));
            deliver(leave(sessionId));
        }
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
        deliver(lobby.moved());
    }

    /**
     * 퇴장한 연결과 플레이어를 제거하고 남은 입장자에게 LEFT를 보낸다.
     * 이미 처리했거나 JOIN하지 않은 연결의 종료에는 알림을 보내지 않는다.
     */
    private List<Outbound> leave(long sessionId) {
        heartbeat.forget(sessionId);
        sessionManager.remove(sessionId);
        PlayerInfo departed = lobby.player(sessionId);
        List<Outbound> outbounds = new ArrayList<>(lobby.leave(sessionId));
        if (departed == null) {
            return outbounds;
        }
        handleGameDeparture(departed.id());
        gameManager
                .cancelLoadingIfParticipantLeft(sessionId)
                .ifPresent(cancelled -> outbounds.addAll(returnToLobby(cancelled)));
        outbounds.addAll(lobby.readyState());
        return outbounds;
    }

    private List<Outbound> cancelTimedOutLoading(long nowMillis) {
        List<Outbound> outbounds = new ArrayList<>();
        gameManager.cancelLoadingIfTimedOut(nowMillis).ifPresent(cancelled -> {
            outbounds.addAll(returnToLobby(cancelled));
            outbounds.addAll(lobby.readyState());
        });
        return outbounds;
    }

    /** 로딩 취소를 알리고, 방장을 뺀 참가자를 준비하지 않은 상태로 되돌린다. */
    private List<Outbound> returnToLobby(ServerMsg.LoadingCancelled cancelled) {
        Outbound notice = toJoinedPlayers(cancelled);
        lobby.resetReady();
        return List.of(notice);
    }

    private List<Outbound> processClientMessage(long sessionId, ClientMsg message, long nowMillis) {
        if (lobby.wasRejected(sessionId) || !sessionManager.contains(sessionId)) {
            return List.of();
        }
        if (gameManager.acceptsClientMessage(message)) {
            return dispatchClientMessage(sessionId, message, nowMillis);
        }
        if (message instanceof ClientMsg.StartRequest) {
            log.debug("게임 시작 무시 sessionId={} reason=PHASE_NOT_LOBBY phase={}", sessionId, gameManager.phase());
            return List.of();
        }
        return message instanceof ClientMsg.Join ? lobby.rejectDuringGame(sessionId) : List.of();
    }

    private List<Outbound> dispatchClientMessage(long sessionId, ClientMsg message, long nowMillis) {
        return switch (message) {
            case ClientMsg.Join join -> {
                List<Outbound> messages = lobby.join(sessionId, join);
                if (!messages.isEmpty() && !lobby.wasRejected(sessionId)) {
                    heartbeat.watch(sessionId, nowMillis);
                }
                yield messages;
            }
            case ClientMsg.Move move -> {
                lobby.move(sessionId, move);
                yield List.of();
            }
            case ClientMsg.GameMoveInput gameMoveInput -> {
                forwardMoveInputToGame(sessionId, gameMoveInput);
                yield List.of();
            }
            case ClientMsg.StartRequest ignored -> tryStartGame(sessionId, nowMillis);
            case ClientMsg.Ready ready -> lobby.changeReady(sessionId, ready.ready());
            case ClientMsg.Chat ignored -> List.of();
            case ClientMsg.LoadComplete loadComplete -> {
                gameManager.completeLoading(sessionId, loadComplete.loadingId());
                yield List.of();
            }
            case ClientMsg.Pong ignored -> {
                heartbeat.recordPong(sessionId, nowMillis);
                yield List.of();
            }
        };
    }

    private void forwardMoveInputToGame(long sessionId, ClientMsg.GameMoveInput gameMoveInput) {
        PlayerInfo player = lobby.player(sessionId);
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

    private List<Outbound> tryStartGame(long sessionId, long nowMillis) {
        if (!lobby.canStart(sessionId)) {
            return List.of();
        }
        List<Outbound> outbounds = new ArrayList<>();
        gameManager
                .tryStartGame(sessionId, lobby.players(), lobby.sessionIds(), nowMillis)
                .ifPresent(loadGame -> {
                    outbounds.addAll(lobby.moved());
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
                gameManager.cancelLoadingIfParticipantMissing(nowMillis, lobby.sessionIds());
        if (cancelled.isEmpty()) {
            return List.of();
        }
        List<Outbound> outbounds = new ArrayList<>(returnToLobby(cancelled.get()));
        outbounds.addAll(lobby.readyState());
        return outbounds;
    }
}
