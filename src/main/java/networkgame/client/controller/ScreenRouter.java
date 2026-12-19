package networkgame.client.controller;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import networkgame.client.audio.SoundPlayer;
import networkgame.client.audio.SoundPlayer.Effect;
import networkgame.client.audio.SoundPlayer.Music;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.ServerMsg;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** EDT에서 등록된 화면을 선택하고 메시지·프레임·입력을 현재 화면으로 전달한다. */
public final class ScreenRouter {
    private static final Logger log = LoggerFactory.getLogger(ScreenRouter.class);
    private final ScreenController lobbyScreen;
    private final Map<ScreenType, Supplier<ScreenController>> screenFactories;
    private final EnumMap<MiniGameType, Supplier<ScreenController>> gameScreenFactories;
    private final Consumer<ClientMsg> send;
    private final Function<ServerMsg.GameResult, ScreenController> resultFactory;
    private Consumer<ScreenController> screenChangeListener = screen -> {};
    private ScreenController currentScreen;
    private RoutePhase routePhase = RoutePhase.LOBBY;
    private final SoundPlayer sounds;
    private Integer localPlayerId;
    private Loading loading;
    private long latestLoadingId;

    private static final class Loading {
        private final long id;
        private final MiniGameType gameType;
        private final long startedNanos = System.nanoTime();
        private final List<ServerMsg.Left> departures = new ArrayList<>();
        private ScreenController gameScreen;

        private Loading(ServerMsg.LoadGame request) {
            id = request.loadingId();
            gameType = request.gameType();
        }

        private long elapsedMillis() {
            return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedNanos);
        }
    }

    public ScreenRouter(
            Map<ScreenType, Supplier<ScreenController>> screenFactories,
            EnumMap<MiniGameType, Supplier<ScreenController>> gameScreenFactories,
            Consumer<ClientMsg> send,
            Function<ServerMsg.GameResult, ScreenController> resultFactory,
            SoundPlayer sounds) {
        this.sounds = Objects.requireNonNull(sounds);
        this.screenFactories = Map.copyOf(screenFactories);
        this.gameScreenFactories = new EnumMap<>(gameScreenFactories);
        this.send = send;
        this.resultFactory = Objects.requireNonNull(resultFactory);
        requireRegisteredScreen(ScreenType.LOADING);
        requireAllGameScreens();
        this.lobbyScreen = createScreen(ScreenType.LOBBY);
        this.currentScreen = lobbyScreen;
    }

    public void setScreenChangeListener(Consumer<ScreenController> listener) {
        screenChangeListener = Objects.requireNonNull(listener);
    }

    boolean isMuted() {
        return sounds.isMuted();
    }

    void toggleMute() {
        sounds.toggleMute();
    }

    public ScreenController currentScreen() {
        return currentScreen;
    }

    public void deactivateCurrentScreen() {
        currentScreen.deactivate();
    }

    public void routeServerMessage(ServerMsg serverMsg) {
        switch (serverMsg) {
            case ServerMsg.Welcome welcome -> {
                currentScreen.handleServerMessage(welcome);
                if (routePhase == RoutePhase.LOBBY) {
                    localPlayerId = welcome.id();
                    sounds.playMusic(Music.BLUE_HOUR_BAKERY);
                }
            }
            case ServerMsg.LoadGame load -> startLoading(load);
            case ServerMsg.Start start -> handleStart(start);
            case ServerMsg.GameResult result -> showResultScreen(result);
            case ServerMsg.LobbyReturned returned -> showLobbyAfterResult(returned);
            case ServerMsg.LoadingCancelled cancelled -> handleLoadingCancelled(cancelled);
            case ServerMsg.Left left -> {
                if (loading != null) loading.departures.add(left);
                if (isShowingGameOrResult()) {
                    lobbyScreen.handleServerMessage(left);
                }
                currentScreen.handleServerMessage(left);
            }
            default -> currentScreen.handleServerMessage(serverMsg);
        }
    }

    public void updateFrame(Set<Direction> pressed, List<Direction> presses) {
        if (shouldForwardKeyPresses(presses)) currentScreen.onKeyPresses(presses);
        currentScreen.updateFrame(routePhase == RoutePhase.LOADING ? Set.of() : pressed);
    }

    private boolean shouldForwardKeyPresses(List<Direction> presses) {
        return routePhase == RoutePhase.GAME && !presses.isEmpty();
    }

    public void sendPendingInput(Set<Direction> pressed) {
        if (routePhase == RoutePhase.LOBBY || routePhase == RoutePhase.GAME) {
            currentScreen.sendPendingInput(pressed);
        }
    }

    boolean isShowingGameOrResult() {
        return routePhase == RoutePhase.GAME || routePhase == RoutePhase.RESULT;
    }

    private void showResultScreen(ServerMsg.GameResult result) {
        if (routePhase != RoutePhase.GAME) {
            log.debug("경기 결과 무시 phase={} gameType={}", routePhase, result.gameType());
            return;
        }

        ScreenController resultScreen = Objects.requireNonNull(resultFactory.apply(result));
        routePhase = RoutePhase.RESULT;
        replaceCurrentScreen(resultScreen);
        log.info(
                "경기 결과 표시 gameType={} standingCount={}",
                result.gameType(),
                result.standings().size());
        playResult(result);
    }

    private void playResult(ServerMsg.GameResult result) {
        boolean won = localPlayerId != null
                && result.standings().stream()
                        .anyMatch(standing -> standing.playerId() == localPlayerId && standing.rank() == 1);
        if (result.gameType() == MiniGameType.DODGE && !won) {
            // 마지막 피격과 결과가 연달아 올 때 탈락음은 끝까지 들려준다.
            sounds.stopAllExcept(Effect.OUT);
            return;
        }
        sounds.stopAll();
        if (result.gameType() == MiniGameType.TRAIN) {
            if (won) sounds.playThen(Effect.TIME_UP, Effect.VICTORY);
            else sounds.play(Effect.TIME_UP);
        } else if (won) {
            sounds.play(Effect.VICTORY);
        }
    }

    private void showLobbyAfterResult(ServerMsg.LobbyReturned returned) {
        if (routePhase != RoutePhase.RESULT) {
            log.debug("LOBBY_RETURNED 무시 phase={}", routePhase);
            return;
        }

        sounds.stopAll();
        lobbyScreen.handleServerMessage(returned);
        routePhase = RoutePhase.LOBBY;
        replaceCurrentScreen(lobbyScreen);
        sounds.playMusic(Music.BLUE_HOUR_BAKERY);
    }

    private void startLoading(ServerMsg.LoadGame load) {
        if (load.loadingId() <= latestLoadingId) {
            log.debug("이전 또는 중복 LOAD_GAME 무시 loadingId={} latestLoadingId={}", load.loadingId(), latestLoadingId);
            return;
        }
        latestLoadingId = load.loadingId();
        loading = new Loading(load);
        routePhase = RoutePhase.LOADING;
        sounds.stopAll();
        try {
            replaceCurrentScreen(createScreen(ScreenType.LOADING));
            loading.gameScreen = createGameScreen(loading.gameType);
        } catch (RuntimeException error) {
            log.error(
                    "경기 화면 준비 실패 loadingId={} gameType={} elapsedMs={}",
                    loading.id,
                    loading.gameType,
                    loading.elapsedMillis(),
                    error);
            return;
        }
        send.accept(new ClientMsg.LoadComplete(loading.id));
        log.info(
                "경기 화면 준비 및 LOAD_COMPLETE 전송 요청 loadingId={} gameType={} elapsedMs={}",
                loading.id,
                loading.gameType,
                loading.elapsedMillis());
    }

    private void handleStart(ServerMsg.Start start) {
        if (loading == null || loading.gameScreen == null) {
            log.debug("준비되지 않았거나 중복된 START 무시 phase={}", routePhase);
            return;
        }

        loading.gameScreen.handleServerMessage(start);
        routePhase = RoutePhase.GAME;
        replaceCurrentScreen(loading.gameScreen);
        sounds.playMusic(Music.forGame(loading.gameType));
        sounds.play(Effect.START);
        log.info("경기 화면 시작 loadingId={} gameType={}", loading.id, loading.gameType);
        loading = null;
    }

    private void handleLoadingCancelled(ServerMsg.LoadingCancelled cancelled) {
        if (loading == null || loading.id != cancelled.loadingId()) {
            log.debug(
                    "다른 회차 취소 무시 loadingId={} currentLoadingId={}",
                    cancelled.loadingId(),
                    loading == null ? null : loading.id);
            return;
        }
        List<ServerMsg.Left> departures = loading.departures;
        loading = null;
        routePhase = RoutePhase.LOBBY;
        replaceCurrentScreen(lobbyScreen);
        sounds.playMusic(Music.BLUE_HOUR_BAKERY);
        for (ServerMsg.Left left : departures) lobbyScreen.handleServerMessage(left);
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

    private void requireRegisteredScreen(ScreenType screenType) {
        if (!screenFactories.containsKey(screenType)) {
            throw new IllegalArgumentException("등록되지 않은 화면: " + screenType);
        }
    }

    private void requireAllGameScreens() {
        for (MiniGameType gameType : MiniGameType.values()) {
            if (!gameScreenFactories.containsKey(gameType)) {
                throw new IllegalArgumentException("등록되지 않은 경기 화면: " + gameType);
            }
        }
    }

    private ScreenController createGameScreen(MiniGameType gameType) {
        Supplier<ScreenController> factory = gameScreenFactories.get(gameType);
        if (factory == null) {
            throw new IllegalArgumentException("등록되지 않은 경기 화면: " + gameType);
        }
        return Objects.requireNonNull(factory.get(), "경기 화면 생성 결과가 없습니다: " + gameType);
    }

    private ScreenController createScreen(ScreenType screenType) {
        Supplier<ScreenController> factory = screenFactories.get(screenType);
        if (factory == null) {
            throw new IllegalArgumentException("등록되지 않은 화면: " + screenType);
        }
        return Objects.requireNonNull(factory.get(), "화면 생성 결과가 없습니다: " + screenType);
    }
}
