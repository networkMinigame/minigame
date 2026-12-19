package networkgame.server.game;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.SequencedMap;
import java.util.Set;
import networkgame.game.MiniGame;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.GamePlayerState;
import networkgame.protocol.GameStanding;
import networkgame.protocol.PlayerInfo;
import networkgame.protocol.ServerMsg;
import networkgame.server.session.Outbound;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 경기 시간을 진행하고 현재 입장자에게 보낼 메시지를 만든다. DispatcherLoop 스레드에서만 호출한다. */
public final class MatchRunner {
    private static final Logger log = LoggerFactory.getLogger(MatchRunner.class);
    private static final long GAME_STATE_SEND_INTERVAL_MILLIS = 33;
    private final GameManager gameManager;
    private final SequencedMap<Long, PlayerInfo> joinedPlayers;
    private long lastGameStateSentMillis;
    private long lastGameUpdateMillis;

    public MatchRunner(GameManager gameManager, SequencedMap<Long, PlayerInfo> joinedPlayers) {
        this.gameManager = gameManager;
        this.joinedPlayers = joinedPlayers;
    }

    private List<Long> sessionIds() {
        return List.copyOf(joinedPlayers.keySet());
    }

    public List<Outbound> tryStartGame(long sessionId, long nowMillis) {
        return gameManager
                .tryStartGame(sessionId, List.copyOf(joinedPlayers.values()), sessionIds(), nowMillis)
                .stream()
                .map(this::toJoinedPlayers)
                .toList();
    }

    public List<Outbound> cancelTimedOutLoading(long nowMillis) {
        return gameManager.cancelLoadingIfTimedOut(nowMillis).stream()
                .map(this::toJoinedPlayers)
                .toList();
    }

    public List<Outbound> participantLeft(long sessionId, int playerId) {
        if (gameManager.phase() == GamePhase.PLAYING || gameManager.phase() == GamePhase.RESULT) {
            log.info(
                    "경기 참가자 퇴장 phase={} sessionId={} playerId={} remaining={}",
                    gameManager.phase(),
                    sessionId,
                    playerId,
                    joinedPlayers.size());
        }
        handleGameDeparture(playerId);
        return gameManager.cancelLoadingIfParticipantLeft(sessionId).stream()
                .map(this::toJoinedPlayers)
                .toList();
    }

    public List<Outbound> startLoadedGame(long nowMillis) {
        Optional<ServerMsg.LoadingCancelled> cancelled =
                gameManager.cancelLoadingIfParticipantMissing(nowMillis, sessionIds());
        if (cancelled.isPresent()) {
            return List.of(toJoinedPlayers(cancelled.get()));
        }
        return gameManager
                .startLoadedGame(nowMillis)
                .map(start -> beginPlaying(start, nowMillis))
                .orElseGet(List::of);
    }

    private List<Outbound> beginPlaying(ServerMsg.Start start, long nowMillis) {
        lastGameUpdateMillis = nowMillis;
        lastGameStateSentMillis = nowMillis;
        return startMessages(start);
    }

    public List<Outbound> finishIfReady(long nowMillis) {
        return gameManager
                .finishRoundIfReady(joinedPlayers.isEmpty(), nowMillis)
                .map(this::finalMessages)
                .orElseGet(List::of);
    }

    private List<Outbound> finalMessages(ServerMsg.GameResult result) {
        List<Outbound> messages = new ArrayList<>(gameMoveState(gameManager.currentGame()));
        List<Long> recipients = resultRecipientSessionIds(result.standings());
        messages.add(new Outbound.Send(recipients, result));
        log.info(
                "경기 결과 전송 대상 gameType={} recipientSessionIds={} standingCount={}",
                result.gameType(),
                recipients,
                result.standings().size());
        return messages;
    }

    private Outbound toJoinedPlayers(ServerMsg message) {
        return new Outbound.Send(sessionIds(), message);
    }

    public List<Outbound> advanceAfterResultIfDue(long nowMillis) {
        if (!gameManager.hasResultDisplayEnded(nowMillis)) {
            return List.of();
        }
        return switch (gameManager.advanceAfterResult(List.copyOf(joinedPlayers.values()), sessionIds(), nowMillis)) {
            case GameManager.LoadNextGame next -> List.of(toJoinedPlayers(next.loadGameMessage()));
            case GameManager.ReturnToLobby returned -> List.of(toJoinedPlayers(returned.lobbyReturnedMessage()));
        };
    }

    /** 지연된 주기를 몰아서 보내지 않고 최신 상태를 한 번만 보낸다. */
    public List<Outbound> gameStatesIfDue(long nowMillis) {
        MiniGame game = gameManager.playingGame();
        if (game == null || !hasGameStateIntervalElapsed(nowMillis)) {
            return List.of();
        }
        lastGameStateSentMillis = nowMillis;
        List<Outbound> outbounds = new ArrayList<>(gameMoveState(game));
        for (ServerMsg message : game.periodicMessages()) {
            outbounds.add(toJoinedPlayers(message));
        }
        return outbounds;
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

    private List<Long> resultRecipientSessionIds(List<GameStanding> standings) {
        Set<Integer> participantIds = resultParticipantIds(standings);
        return sessionIds().stream()
                .filter(sessionId ->
                        participantIds.contains(joinedPlayers.get(sessionId).id()))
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
        for (PlayerInfo player : joinedPlayers.values()) {
            joinedPlayerIds.add(player.id());
        }
        return game.playerMoveStates().stream()
                .filter(player -> joinedPlayerIds.contains(player.id()))
                .toList();
    }

    /** 새 입력을 지난 시간에 소급 적용하지 않도록 큐 처리 전에 직전 입력으로 갱신한다. */
    public void updateCurrentGame(long nowMillis) {
        MiniGame currentGame = gameManager.playingGame();
        if (currentGame == null) {
            return;
        }
        long elapsedMillis = nowMillis - lastGameUpdateMillis;
        if (elapsedMillis <= 0) {
            return;
        }
        lastGameUpdateMillis = nowMillis;
        currentGame.updateGame(elapsedMillis);
    }

    public void forwardTrainAnswer(long sessionId, ClientMsg.TrainCount answer) {
        PlayerInfo player = joinedPlayers.get(sessionId);
        if (player == null) {
            log.debug("열차 답안 무시 sessionId={} reason=NOT_JOINED", sessionId);
            return;
        }
        MiniGame game = gameManager.playingGame();
        if (game != null && !game.handleGameSpecificInput(player.id(), answer)) {
            log.debug("열차 답안 무시 playerId={} reason=WRONG_GAME", player.id());
        }
    }

    public void forwardMoveInputToGame(long sessionId, ClientMsg.GameMoveInput gameMoveInput) {
        PlayerInfo player = joinedPlayers.get(sessionId);
        if (player == null) {
            log.debug("경기 이동 입력 무시 sessionId={} reason=NOT_JOINED", sessionId);
            return;
        }
        MiniGame currentGame = gameManager.playingGame();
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

    private void handleGameDeparture(int playerId) {
        MiniGame currentGame = gameManager.currentGame();
        switch (gameManager.phase()) {
            case LOADING -> currentGame.participantLeftWhileLoading(playerId);
            case PLAYING -> currentGame.participantLeftWhilePlaying(playerId);
            case LOBBY, RESULT -> {}
        }
    }

    private List<Outbound> startMessages(ServerMsg.Start start) {
        log.info("로딩 완료 START 전송");
        List<Outbound> outbounds = new ArrayList<>();
        outbounds.add(toJoinedPlayers(start));
        // 로딩 중에는 로딩 화면이 메시지를 받으므로 경기 화면에 줄 승객 배치는 START 뒤에 보낸다.
        for (ServerMsg message : gameManager.playingGame().messagesAfterStart()) {
            outbounds.add(toJoinedPlayers(message));
        }
        return outbounds;
    }
}
