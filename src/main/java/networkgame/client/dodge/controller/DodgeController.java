package networkgame.client.dodge.controller;

import java.awt.image.BufferedImage;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import javax.swing.JComponent;
import networkgame.client.controller.ScreenController;
import networkgame.client.dodge.model.DodgeState;
import networkgame.client.dodge.view.DodgeView;
import networkgame.client.dodge.view.assets.DodgeAssets;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.ServerMsg;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class DodgeController implements ScreenController {
    private static final Logger log = LoggerFactory.getLogger(DodgeController.class);
    private final DodgeState state = new DodgeState();
    private final DodgeView view;
    private final Consumer<ClientMsg> send;
    private Set<Direction> pressedDirections = Set.of();
    private Set<Direction> lastSentDirections = Set.of();
    private boolean moveInputActive;

    public DodgeController(DodgeAssets assets, IntFunction<BufferedImage> catSprite, Consumer<ClientMsg> send) {
        this.send = send;
        view = new DodgeView(state::findAll, assets, catSprite);
        log.info("경기 화면 준비 완료");
    }

    @Override
    public JComponent view() {
        return view;
    }

    @Override
    public String windowTitle() {
        return "미니게임 · 어깨빵 피하기";
    }

    @Override
    public void handleServerMessage(ServerMsg serverMsg) {
        switch (serverMsg) {
            case ServerMsg.Left left -> {
                state.removeByPlayerId(left.id());
                log.info(
                        "경기 참가자 퇴장 playerId={} remaining={}",
                        left.id(),
                        state.findAll().size());
            }
            case ServerMsg.Start start -> {
                if (state.start(start.players())) {
                    moveInputActive = true;
                    log.info("경기 시작 상태 반영 participants={}", state.findAll());
                } else {
                    log.debug("중복 START 무시");
                }
            }
            default -> {}
        }
    }

    @Override
    public void updateFrame(Set<Direction> pressed) {
        if (moveInputActive) {
            pressedDirections = Set.copyOf(pressed);
        }
        view.repaint();
    }

    @Override
    public void sendPendingInput() {
        if (!hasUnsentMoveInput()) {
            return;
        }
        send.accept(new ClientMsg.GameMoveInput(pressedDirections));
        lastSentDirections = pressedDirections;
        log.trace("경기 방향 입력 전송 directions={}", pressedDirections);
    }

    private boolean hasUnsentMoveInput() {
        return moveInputActive && !pressedDirections.equals(lastSentDirections);
    }

    @Override
    public void deactivate() {
        pressedDirections = Set.of();
        sendPendingInput();
        moveInputActive = false;
    }
}
