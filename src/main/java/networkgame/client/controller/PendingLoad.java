package networkgame.client.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.ServerMsg;

/** LOAD_GAME부터 시작 또는 취소까지 한 회차의 준비 상태와 퇴장 순서를 보관한다. */
final class PendingLoad {

    private final ServerMsg.LoadGame request;
    private final long startedNanos = System.nanoTime();
    private final List<ServerMsg.Left> departures = new ArrayList<>();
    private ScreenController preparedGameScreen;
    private boolean acknowledged;

    PendingLoad(ServerMsg.LoadGame request) {
        this.request = request;
    }

    long loadingId() {
        return request.loadingId();
    }

    MiniGameType gameType() {
        return request.gameType();
    }

    long elapsedMillis() {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedNanos);
    }

    void setPreparedGameScreen(ScreenController gameScreen) {
        preparedGameScreen = gameScreen;
    }

    ScreenController preparedGameScreen() {
        return preparedGameScreen;
    }

    boolean markAcknowledged() {
        if (acknowledged) return false;
        acknowledged = true;
        return true;
    }

    void recordDeparture(ServerMsg.Left departure) {
        departures.add(departure);
    }

    List<ServerMsg.Left> departures() {
        return List.copyOf(departures);
    }
}
