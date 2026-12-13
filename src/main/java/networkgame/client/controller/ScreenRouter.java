package networkgame.client.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.ServerMsg;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** EDT에서 등록된 화면을 선택하고 메시지·프레임·입력을 현재 화면으로 전달한다. */
public final class ScreenRouter {
    private static final Logger log = LoggerFactory.getLogger(ScreenRouter.class);
    private final ScreenController lobbyScreen;
    private final Map<ScreenType, Supplier<ScreenController>> screenFactories;
    private final ScreenType gameScreenType;
    private final Consumer<ClientMsg> send;
    private Consumer<ScreenController> screenChangeListener = screen -> {};
    private final List<ServerMsg.Left> departuresDuringLoading = new ArrayList<>();
    private ScreenController currentScreen;
    private RoutePhase routePhase = RoutePhase.LOBBY;
    private boolean gameScreenPrepared;
    private Long loadingId;
    private long latestLoadingId;

    public ScreenRouter(
            Map<ScreenType, Supplier<ScreenController>> screenFactories,
            ScreenType gameScreenType,
            Consumer<ClientMsg> send) {
        this.screenFactories = Map.copyOf(screenFactories);
        this.gameScreenType = Objects.requireNonNull(gameScreenType);
        this.send = send;
        if (!this.screenFactories.containsKey(gameScreenType)) {
            throw new IllegalArgumentException("등록되지 않은 경기 화면: " + gameScreenType);
        }
        this.lobbyScreen = createScreen(ScreenType.LOBBY);
        this.currentScreen = lobbyScreen;
    }

    public void setScreenChangeListener(Consumer<ScreenController> listener) {
        screenChangeListener = Objects.requireNonNull(listener);
    }

    public ScreenController currentScreen() {
        return currentScreen;
    }

    public void deactivateCurrentScreen() {
        currentScreen.deactivate();
    }

    public void routeServerMessage(ServerMsg serverMsg) {
        switch (serverMsg) {
            case ServerMsg.LoadGame load -> prepareGameScreenAndSendLoadComplete(load.loadingId());
            case ServerMsg.Start start -> startPreparedGameScreen(start);
            case ServerMsg.LoadingCancelled cancelled -> cancelLoadingAndReturnToLobby(cancelled);
            case ServerMsg.Left left -> {
                if (routePhase == RoutePhase.LOADING) departuresDuringLoading.add(left);
                currentScreen.handleServerMessage(left);
            }
            default -> currentScreen.handleServerMessage(serverMsg);
        }
    }

    public void updateFrame(Set<Direction> pressed) {
        currentScreen.updateFrame(routePhase == RoutePhase.LOADING ? Set.of() : pressed);
    }

    public void sendPendingInput() {
        if (routePhase != RoutePhase.LOADING) currentScreen.sendPendingInput();
    }

    private boolean isDuplicateOrOlderLoadingRequest(long requestedLoadingId) {
        return requestedLoadingId <= latestLoadingId;
    }

    private boolean hasPreparedGameScreen() {
        return routePhase == RoutePhase.LOADING && gameScreenPrepared;
    }

    private boolean isCurrentLoading(long candidateLoadingId) {
        return loadingId != null && loadingId.longValue() == candidateLoadingId;
    }

    private void prepareGameScreenAndSendLoadComplete(long requestedLoadingId) {
        if (isDuplicateOrOlderLoadingRequest(requestedLoadingId)) {
            log.debug("중복 또는 이전 LOAD_GAME 무시 loadingId={}", requestedLoadingId);
            return;
        }
        latestLoadingId = requestedLoadingId;
        loadingId = requestedLoadingId;
        routePhase = RoutePhase.LOADING;
        gameScreenPrepared = false;
        departuresDuringLoading.clear();
        try {
            ScreenController gameScreen = createScreen(gameScreenType);
            replaceCurrentScreen(gameScreen);
            gameScreenPrepared = true;
            send.accept(new ClientMsg.LoadComplete(requestedLoadingId));
            log.info("경기 화면 준비 및 LOAD_COMPLETE 전송 loadingId={}", requestedLoadingId);
        } catch (RuntimeException error) {
            log.error("경기 화면 준비 실패 loadingId={}", requestedLoadingId, error);
        }
    }

    private void startPreparedGameScreen(ServerMsg.Start start) {
        if (!hasPreparedGameScreen()) {
            log.debug("준비되지 않았거나 중복된 START 무시");
            return;
        }
        currentScreen.handleServerMessage(start);
        routePhase = RoutePhase.GAME;
        log.info("경기 화면 시작 loadingId={}", loadingId);
        loadingId = null;
        departuresDuringLoading.clear();
    }

    private void cancelLoadingAndReturnToLobby(ServerMsg.LoadingCancelled cancelled) {
        if (!isCurrentLoading(cancelled.loadingId())) {
            log.debug("현재 로딩과 다른 취소 무시 loadingId={}", cancelled.loadingId());
            return;
        }
        loadingId = null;
        routePhase = RoutePhase.LOBBY;
        gameScreenPrepared = false;
        replaceCurrentScreen(lobbyScreen);
        for (ServerMsg.Left left : departuresDuringLoading) lobbyScreen.handleServerMessage(left);
        departuresDuringLoading.clear();
        lobbyScreen.handleServerMessage(cancelled);
        log.info("로딩 취소 후 로비 복귀 loadingId={}", cancelled.loadingId());
    }

    private void replaceCurrentScreen(ScreenController screen) {
        if (currentScreen.equals(screen)) return;
        currentScreen.deactivate();
        currentScreen = screen;
        log.info("화면 전환 phase={} controller={}", routePhase, screen.getClass().getSimpleName());
        screenChangeListener.accept(screen);
    }

    private ScreenController createScreen(ScreenType screenType) {
        Supplier<ScreenController> factory = screenFactories.get(screenType);
        if (factory == null) {
            throw new IllegalArgumentException("등록되지 않은 화면: " + screenType);
        }
        return Objects.requireNonNull(factory.get(), "화면 생성 결과가 없습니다: " + screenType);
    }
}
