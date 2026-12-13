package networkgame.client.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import networkgame.client.network.Client;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.ServerMsg;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 서버 메시지·프레임·입력을 받아 현재 화면에 넘기고 로딩·시작·취소에 따라 화면을 바꾼다.
 * 창 표시와 종료는 {@link ScreenWindow}에 맡긴다. 네트워크 콜백은 EDT로 넘겨 처리한다.
 */
public final class ScreenRouter {
    private static final Logger log = LoggerFactory.getLogger(ScreenRouter.class);
    private static final int FRAME_MILLIS = 16;
    private static final int INPUT_SEND_MILLIS = 33;
    private final ScreenController lobbyScreen;
    private final Supplier<ScreenController> createGameScreen;
    private final Consumer<ClientMsg> send;
    private final ScreenWindow window;
    private final List<ServerMsg.Left> departuresDuringLoading = new ArrayList<>();
    private ScreenController currentScreen;
    private RoutePhase routePhase = RoutePhase.LOBBY;
    private boolean gameScreenPrepared;
    private Long loadingId;
    private long latestLoadingId;
    private Timer[] timers = {};

    public ScreenRouter(
            ScreenController lobbyScreen,
            Supplier<ScreenController> createGameScreen,
            Consumer<ClientMsg> send,
            ScreenWindow window) {
        this.lobbyScreen = lobbyScreen;
        this.createGameScreen = createGameScreen;
        this.currentScreen = lobbyScreen;
        this.send = send;
        this.window = window;
    }

    /** 창을 띄우고 타이머와 메시지 수신을 시작한 뒤 JOIN을 보낸다. EDT에서 호출한다. */
    public void start(Client client, ClientMsg.Join join) {
        window.open(currentScreen, this::stopScreenUpdates);
        timers = new Timer[] {
            new Timer(FRAME_MILLIS, event -> updateFrame(window.pressedKeys())),
            new Timer(INPUT_SEND_MILLIS, event -> sendPendingInput())
        };
        for (Timer timer : timers) {
            timer.start();
        }
        client.start(
                serverMsg -> SwingUtilities.invokeLater(() -> handleServerMessageIfOpen(serverMsg)),
                () -> SwingUtilities.invokeLater(this::closeOnConnectionLost));
        client.send(join);
    }

    public ScreenController currentScreen() {
        return currentScreen;
    }

    private void handleServerMessageIfOpen(ServerMsg serverMsg) {
        if (window.isClosing()) {
            return;
        }
        if (serverMsg instanceof ServerMsg.Reject reject) {
            stopScreenUpdates();
            window.closeOnReject(reject.reason());
            return;
        }
        routeServerMessage(serverMsg);
        window.updateTitle(currentScreen.windowTitle());
    }

    private void closeOnConnectionLost() {
        if (window.isClosing()) {
            return;
        }
        stopScreenUpdates();
        window.closeOnConnectionLost();
    }

    private void stopScreenUpdates() {
        currentScreen.deactivate();
        for (Timer timer : timers) {
            timer.stop();
        }
    }

    public void routeServerMessage(ServerMsg serverMsg) {
        switch (serverMsg) {
            case ServerMsg.LoadGame load -> prepareGameScreenAndSendLoadComplete(load.loadingId());
            case ServerMsg.Start start -> startPreparedGame(start);
            case ServerMsg.LoadingCancelled cancelled -> cancelLoadingAndReturnToLobby(cancelled);
            case ServerMsg.Left left -> {
                if (routePhase == RoutePhase.LOADING) departuresDuringLoading.add(left);
                currentScreen.handle(left);
            }
            default -> currentScreen.handle(serverMsg);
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
            ScreenController gameScreen = createGameScreen.get();
            replaceCurrentScreen(gameScreen);
            gameScreenPrepared = true;
            send.accept(new ClientMsg.LoadComplete(requestedLoadingId));
            log.info("경기 화면 준비 및 LOAD_COMPLETE 전송 loadingId={}", requestedLoadingId);
        } catch (RuntimeException error) {
            log.error("경기 화면 준비 실패 loadingId={}", requestedLoadingId, error);
        }
    }

    private void startPreparedGame(ServerMsg.Start start) {
        if (!hasPreparedGameScreen()) {
            log.debug("준비되지 않았거나 중복된 START 무시");
            return;
        }
        currentScreen.handle(start);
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
        for (ServerMsg.Left left : departuresDuringLoading) lobbyScreen.handle(left);
        departuresDuringLoading.clear();
        lobbyScreen.handle(cancelled);
        log.info("로딩 취소 후 로비 복귀 loadingId={}", cancelled.loadingId());
    }

    private void replaceCurrentScreen(ScreenController screen) {
        if (currentScreen.equals(screen)) return;
        currentScreen.deactivate();
        currentScreen = screen;
        log.info("화면 전환 phase={} controller={}", routePhase, screen.getClass().getSimpleName());
        window.showScreen(screen);
    }
}
