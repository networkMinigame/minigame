package networkgame.client.minigame.train.controller;

import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import javax.swing.JComponent;
import networkgame.client.controller.ScreenController;
import networkgame.client.minigame.train.model.TrainState;
import networkgame.client.minigame.train.view.CatSpriteLookup;
import networkgame.client.minigame.train.view.TrainView;
import networkgame.client.minigame.train.view.assets.TrainAssets;
import networkgame.game.train.Passenger;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.ServerMsg;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class TrainController implements ScreenController {
    private static final Logger log = LoggerFactory.getLogger(TrainController.class);
    private final TrainState state = new TrainState();
    private final TrainView view;
    private final Consumer<ClientMsg> send;
    private Set<Direction> lastSentDirections = Set.of();
    private boolean moveInputActive;

    public TrainController(
            TrainAssets trainAssets, CatSpriteLookup catSprites, int localPlayerId, Consumer<ClientMsg> send) {
        this.send = send;
        // 승객은 아직 서버에서 받지 않는다.
        IntFunction<List<Passenger>> noPassengers = playerId -> List.of();
        view = new TrainView(trainAssets, catSprites, localPlayerId, state::findAll, noPassengers);
        log.info("열차 경기 화면 준비 완료 localPlayerId={}", localPlayerId);
    }

    @Override
    public JComponent view() {
        return view;
    }

    @Override
    public String windowTitle() {
        return "미니게임 · 열차 승객 세기";
    }

    @Override
    public void handleServerMessage(ServerMsg serverMsg) {
        switch (serverMsg) {
            case ServerMsg.GameMoveState movement -> state.moveAll(movement.players());
            case ServerMsg.Left left -> {
                state.removeByPlayerId(left.id());
                log.info(
                        "열차 경기 참가자 퇴장 playerId={} remaining={}",
                        left.id(),
                        state.findAll().size());
            }
            case ServerMsg.Start start -> {
                if (state.start(start.players())) {
                    moveInputActive = true;
                    log.info("열차 경기 시작 상태 반영 participants={}", state.findAll());
                } else {
                    log.debug("중복 START 무시");
                }
            }
            default -> {}
        }
    }

    @Override
    public void updateFrame(Set<Direction> pressed) {
        view.repaint();
    }

    @Override
    public void sendPendingInput(Set<Direction> pressed) {
        if (!shouldSendInput(pressed)) return;

        ClientMsg.GameMoveInput input = new ClientMsg.GameMoveInput(pressed);
        send.accept(input);
        lastSentDirections = input.pressedDirections();
        log.trace("열차 경기 방향 입력 전송 directions={}", lastSentDirections);
    }

    private boolean shouldSendInput(Set<Direction> pressed) {
        return moveInputActive && !lastSentDirections.equals(pressed);
    }

    @Override
    public void deactivate() {
        sendPendingInput(Set.of());
        moveInputActive = false;
    }
}
