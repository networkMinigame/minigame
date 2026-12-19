package networkgame.client.screen.train.controller;

import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import javax.swing.JComponent;
import networkgame.client.audio.SoundPlayer.Effect;
import networkgame.client.controller.ScreenController;
import networkgame.client.screen.train.model.TrainState;
import networkgame.client.screen.train.view.CatSpriteLookup;
import networkgame.client.screen.train.view.TrainView;
import networkgame.client.screen.train.view.assets.TrainAssets;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.ServerMsg;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class TrainController implements ScreenController {
    private static final Logger log = LoggerFactory.getLogger(TrainController.class);
    private final TrainState state = new TrainState();
    private final TrainView view;
    private final Consumer<Effect> play;
    private final Consumer<ClientMsg> send;
    private Set<Direction> lastSentDirections = Set.of();
    private boolean inputActive;

    public TrainController(
            TrainAssets trainAssets, CatSpriteLookup catSprites, int localPlayerId, Consumer<ClientMsg> send) {
        this(trainAssets, catSprites, localPlayerId, send, ignored -> {});
    }

    public TrainController(
            TrainAssets trainAssets,
            CatSpriteLookup catSprites,
            int localPlayerId,
            Consumer<ClientMsg> send,
            Consumer<Effect> play) {
        this.play = play;
        this.send = send;
        view = new TrainView(
                trainAssets,
                catSprites,
                localPlayerId,
                state::findAll,
                state::passengersOf,
                state::localCount,
                this::remainingSeconds);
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
            case ServerMsg.Left left -> removeLeftPlayer(left);
            case ServerMsg.Start start -> startMatch(start);
            case ServerMsg.TrainPassengers trainPassengers -> placePassengers(trainPassengers);
            default -> {}
        }
    }

    private void removeLeftPlayer(ServerMsg.Left left) {
        state.removeByPlayerId(left.id());
        log.info(
                "열차 경기 참가자 퇴장 playerId={} remaining={}",
                left.id(),
                state.findAll().size());
    }

    private void startMatch(ServerMsg.Start start) {
        if (!state.start(start.players())) {
            log.debug("중복 START 무시");
            return;
        }
        state.startTimer(System.nanoTime());
        play.accept(Effect.TRAIN_DOOR);
        inputActive = true;
        log.info("열차 경기 시작 상태 반영 participants={}", state.findAll());
    }

    private void placePassengers(ServerMsg.TrainPassengers trainPassengers) {
        state.placePassengers(trainPassengers.players());
        log.info("열차 승객 배치 반영 players={}", trainPassengers.players().size());
    }

    @Override
    public void onKeyPresses(List<Direction> presses) {
        if (!inputActive) return;

        int previousCount = state.localCount();
        // 0에서 ↓ 다음 ↑를 누르면 1이 되므로 같은 프레임 안에서도 순서를 지킨다.
        for (Direction direction : presses) {
            if (direction == Direction.UP) state.countUp();
            if (direction == Direction.DOWN) state.countDown();
        }
        int count = state.localCount();
        if (count == previousCount) return;
        send.accept(new ClientMsg.TrainCount(count));
        play.accept(count > previousCount ? Effect.TRAIN_COUNT_UP : Effect.TRAIN_COUNT_DOWN);
    }

    @Override
    public void updateFrame(Set<Direction> pressed) {
        view.repaint();
    }

    private int remainingSeconds() {
        return state.remainingSeconds(System.nanoTime());
    }

    int localCount() {
        return state.localCount();
    }

    @Override
    public void sendPendingInput(Set<Direction> pressed) {
        if (!shouldSendMoveInput(pressed)) return;

        ClientMsg.GameMoveInput input = new ClientMsg.GameMoveInput(pressed);
        send.accept(input);
        lastSentDirections = input.pressedDirections();
        log.trace("열차 경기 방향 입력 전송 directions={}", lastSentDirections);
    }

    private boolean shouldSendMoveInput(Set<Direction> pressed) {
        return inputActive && !lastSentDirections.equals(pressed);
    }

    @Override
    public void deactivate() {
        sendPendingInput(Set.of());
        inputActive = false;
    }
}
