package networkgame.client.screen.train.controller;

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
    private Set<Direction> lastFramePressed = Set.of();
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
    public void updateFrame(Set<Direction> pressed) {
        int previousCount = state.localCount();
        countNewlyPressed(pressed);
        sendCountIfChanged(previousCount);
        view.repaint();
    }

    private void sendCountIfChanged(int previousCount) {
        int count = state.localCount();
        if (count == previousCount) return;
        send.accept(new ClientMsg.TrainCount(count));
        play.accept(count > previousCount ? Effect.TRAIN_COUNT_UP : Effect.TRAIN_COUNT_DOWN);
    }

    // ArrowKeys는 누르고 있는 동안 같은 키를 계속 알려 주므로 직전 프레임에 없던 키만 센다.
    private void countNewlyPressed(Set<Direction> pressed) {
        Set<Direction> previousPressed = lastFramePressed;
        lastFramePressed = Set.copyOf(pressed);
        if (!inputActive) return;

        if (isNewlyPressed(Direction.UP, pressed, previousPressed)) state.countUp();
        if (isNewlyPressed(Direction.DOWN, pressed, previousPressed)) state.countDown();
    }

    private static boolean isNewlyPressed(Direction key, Set<Direction> pressed, Set<Direction> previousPressed) {
        return pressed.contains(key) && !previousPressed.contains(key);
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
