package networkgame.client.input;

import java.util.Set;
import java.util.function.Consumer;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.MiniGameType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class GameMoveSender {
    private static final Logger log = LoggerFactory.getLogger(GameMoveSender.class);
    private final MiniGameType gameType;
    private final Consumer<ClientMsg> send;
    private Set<Direction> lastSent = Set.of();
    private boolean active;

    public GameMoveSender(MiniGameType gameType, Consumer<ClientMsg> send) {
        this.gameType = gameType;
        this.send = send;
    }

    public boolean isActive() {
        return active;
    }

    public void activate() {
        active = true;
    }

    public void sendIfChanged(Set<Direction> pressed) {
        if (active && !lastSent.equals(pressed)) enqueue(pressed, "INPUT");
    }

    public void deactivate() {
        if (active && !lastSent.isEmpty()) enqueue(Set.of(), "DEACTIVATE");
        active = false;
    }

    private void enqueue(Set<Direction> directions, String reason) {
        ClientMsg.GameMoveInput input = new ClientMsg.GameMoveInput(directions);
        send.accept(input);
        lastSent = input.pressedDirections();
        log.trace("경기 방향 입력 전송 요청 gameType={} directions={} reason={}", gameType, lastSent, reason);
    }
}
