package networkgame.client.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.ServerMsg;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** EDT에서 로딩·시작·취소에 따른 화면 전환을 처리한다. */
final class GameScreenTransition {
    private static final Logger log = LoggerFactory.getLogger(GameScreenTransition.class);
    private final ScreenController lobbyScreen;
    private final Supplier<ScreenController> createGameScreen;
    private final Consumer<ScreenController> switchToScreen;
    private final Consumer<ClientMsg> send;
    private final List<ServerMsg.Left> departuresDuringLoading = new ArrayList<>();
    private ScreenController preparedGameScreen;
    private Long loadingId;
    private long latestLoadingId;

    GameScreenTransition(
            ScreenController lobbyScreen,
            Supplier<ScreenController> createGameScreen,
            Consumer<ScreenController> switchToScreen,
            Consumer<ClientMsg> send) {
        this.lobbyScreen = lobbyScreen;
        this.createGameScreen = createGameScreen;
        this.switchToScreen = switchToScreen;
        this.send = send;
    }

    boolean handleTransitionMessage(ServerMsg serverMsg) {
        switch (serverMsg) {
            case ServerMsg.LoadGame load -> prepareGameScreenAndConfirmLoading(load.loadingId());
            case ServerMsg.Start start -> applyStartToPreparedScreen(start);
            case ServerMsg.LoadingCancelled cancelled -> cancelLoadingAndReturnToLobby(cancelled);
            case ServerMsg.Left left -> {
                if (isLoading()) departuresDuringLoading.add(left);
                return false;
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    boolean isLoading() {
        return loadingId != null;
    }

    private boolean isDuplicateOrOlderLoadingRequest(long requestedLoadingId) {
        return requestedLoadingId <= latestLoadingId;
    }

    private boolean hasPreparedGameScreen() {
        return isLoading() && preparedGameScreen != null;
    }

    private boolean isCurrentLoading(long candidateLoadingId) {
        return loadingId != null && loadingId.longValue() == candidateLoadingId;
    }

    private void prepareGameScreenAndConfirmLoading(long requestedLoadingId) {
        if (isDuplicateOrOlderLoadingRequest(requestedLoadingId)) {
            log.debug("중복 또는 이전 LOAD_GAME 무시 loadingId={}", requestedLoadingId);
            return;
        }
        latestLoadingId = requestedLoadingId;
        loadingId = requestedLoadingId;
        preparedGameScreen = null;
        departuresDuringLoading.clear();
        try {
            ScreenController gameScreen = createGameScreen.get();
            switchToScreen.accept(gameScreen);
            preparedGameScreen = gameScreen;
            send.accept(new ClientMsg.LoadComplete(requestedLoadingId));
            log.info("경기 화면 준비 및 LOAD_COMPLETE 전송 loadingId={}", requestedLoadingId);
        } catch (RuntimeException error) {
            log.error("경기 화면 준비 실패 loadingId={}", requestedLoadingId, error);
        }
    }

    private void applyStartToPreparedScreen(ServerMsg.Start start) {
        if (!hasPreparedGameScreen()) {
            log.debug("준비되지 않았거나 중복된 START 무시");
            return;
        }
        preparedGameScreen.handle(start);
        loadingId = null;
        departuresDuringLoading.clear();
    }

    private void cancelLoadingAndReturnToLobby(ServerMsg.LoadingCancelled cancelled) {
        if (!isCurrentLoading(cancelled.loadingId())) {
            log.debug("현재 로딩과 다른 취소 무시 loadingId={}", cancelled.loadingId());
            return;
        }
        loadingId = null;
        preparedGameScreen = null;
        switchToScreen.accept(lobbyScreen);
        for (ServerMsg.Left left : departuresDuringLoading) lobbyScreen.handle(left);
        departuresDuringLoading.clear();
        lobbyScreen.handle(cancelled);
        log.info("로딩 취소 후 로비 복귀 loadingId={}", cancelled.loadingId());
    }
}
