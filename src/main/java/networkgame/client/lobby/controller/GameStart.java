package networkgame.client.lobby.controller;

import java.util.function.Consumer;
import networkgame.protocol.ClientMsg;

/**
 * LOAD_GAME부터 START까지 내 고양이를 멈춰 두고, 경기 화면을 준비한 뒤 완료를 알린다.
 * <p>EDT에서만 부른다. 보내는 방법과 화면 준비는 생성할 때 받아서, 소켓과 창 없이 테스트할 수 있다.</p>
 */
final class GameStart {
    private final Consumer<ClientMsg> send;
    private final Runnable prepareArena;

    private boolean loading;

    GameStart(Consumer<ClientMsg> send, Runnable prepareArena) {
        this.send = send;
        this.prepareArena = prepareArena;
    }

    void load(long loadingId) {
        loading = true;
        prepareArena.run();
        send.accept(new ClientMsg.LoadComplete(loadingId));
    }

    void start() {
        loading = false;
    }

    boolean canMove() {
        return !loading;
    }
}
