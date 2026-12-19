package networkgame.client.screen.dodge.controller;

import java.awt.image.BufferedImage;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import javax.swing.JComponent;
import networkgame.client.controller.ScreenController;
import networkgame.client.screen.dodge.model.DodgeState;
import networkgame.client.screen.dodge.view.DodgeView;
import networkgame.client.screen.dodge.view.assets.DodgeAssets;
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
    private Set<Direction> lastSentDirections = Set.of();
    private boolean moveInputActive;
    private boolean warnedAboutUp;

    public DodgeController(
            DodgeAssets assets, BiFunction<Integer, Direction, BufferedImage> catSprite, Consumer<ClientMsg> send) {
        this.send = send;
        view = new DodgeView(state::players, state::dogs, assets, catSprite);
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
            case ServerMsg.DogWaveState wave -> {
                if (!warnedAboutUp && wave.dogs().stream().anyMatch(dog -> dog.direction() == Direction.UP)) {
                    log.warn("지원하지 않는 강아지 방향 수신 direction=UP");
                    warnedAboutUp = true;
                }
                state.replaceDogs(wave.dogs());
            }
            case ServerMsg.GameMoveState snapshot -> state.applyPlayerStates(snapshot.players());
            case ServerMsg.Left left -> {
                state.removeByPlayerId(left.id());
                log.info(
                        "경기 참가자 퇴장 playerId={} remaining={}",
                        left.id(),
                        state.players().size());
            }
            case ServerMsg.Start start -> {
                if (state.start(start.players())) {
                    moveInputActive = true;
                    log.info("경기 시작 상태 반영 participants={}", state.players());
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
        if (!moveInputActive || lastSentDirections.equals(pressed)) return;

        ClientMsg.GameMoveInput input = new ClientMsg.GameMoveInput(pressed);
        send.accept(input);
        lastSentDirections = input.pressedDirections();
        log.trace("경기 방향 입력 전송 directions={}", lastSentDirections);
    }

    @Override
    public void deactivate() {
        sendPendingInput(Set.of());
        moveInputActive = false;
    }
}
