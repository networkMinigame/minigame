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
    private final MiniGameType miniGameType;
    private final Consumer<ClientMsg> clientMessageSender;
    private Set<Direction> lastSentDirections = Set.of();
    private boolean active;

    public GameMoveSender(MiniGameType miniGameType, Consumer<ClientMsg> clientMessageSender) {
        this.miniGameType = miniGameType;
        this.clientMessageSender = clientMessageSender;
    }

    public boolean isActive() {
        return active;
    }

    public void activate() {
        active = true;
    }

    public void sendIfChanged(Set<Direction> pressed) {
        if (active && !lastSentDirections.equals(pressed)) enqueue(pressed, "INPUT");
    }

    public void deactivate() {
        if (active && !lastSentDirections.isEmpty()) enqueue(Set.of(), "DEACTIVATE");
        active = false;
    }

    private void enqueue(Set<Direction> directions, String reason) {
        ClientMsg.GameMoveInput input = new ClientMsg.GameMoveInput(directions);
        clientMessageSender.accept(input);
        lastSentDirections = input.pressedDirections();
        log.trace("경기 방향 입력 전송 요청 gameType={} directions={} reason={}", miniGameType, lastSentDirections, reason);
    }
}
