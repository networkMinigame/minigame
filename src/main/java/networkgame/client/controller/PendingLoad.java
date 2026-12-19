package networkgame.client.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.ServerMsg;

/** LOAD_GAME부터 시작 또는 취소까지 한 회차의 준비 상태와 퇴장 순서를 보관한다. */
final class PendingLoad {

    private final ServerMsg.LoadGame loadGameRequest;
    private final long startedNanos = System.nanoTime();
    private final List<ServerMsg.Left> departureMessages = new ArrayList<>();
    private ScreenController preparedGameScreenController;
    private boolean acknowledged;

    PendingLoad(ServerMsg.LoadGame loadGameRequest) {
        this.loadGameRequest = loadGameRequest;
    }

    long loadingId() {
        return loadGameRequest.loadingId();
    }

    MiniGameType gameType() {
        return loadGameRequest.gameType();
    }

    long elapsedMillis() {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedNanos);
    }

    void setPreparedGameScreen(ScreenController gameScreenController) {
        preparedGameScreenController = gameScreenController;
    }

    ScreenController preparedGameScreen() {
        return preparedGameScreenController;
    }

    boolean markAcknowledged() {
        if (acknowledged) return false;
        acknowledged = true;
        return true;
    }

    void recordDeparture(ServerMsg.Left departure) {
        departureMessages.add(departure);
    }

    List<ServerMsg.Left> departures() {
        return List.copyOf(departureMessages);
    }
}
