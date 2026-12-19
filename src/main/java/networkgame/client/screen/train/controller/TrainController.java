package networkgame.client.screen.train.controller;

import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import javax.swing.JComponent;
import networkgame.client.audio.SoundPlayer.Effect;
import networkgame.client.controller.ScreenController;
import networkgame.client.input.GameMoveSender;
import networkgame.client.screen.train.model.TrainState;
import networkgame.client.screen.train.view.CatSpriteLookup;
import networkgame.client.screen.train.view.TrainView;
import networkgame.client.screen.train.view.assets.TrainAssets;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.ServerMsg;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class TrainController implements ScreenController {
    private static final Logger log = LoggerFactory.getLogger(TrainController.class);
    private final TrainState trainState = new TrainState();
    private final TrainView trainView;
    private final Consumer<Effect> effectPlayer;
    private final Consumer<ClientMsg> clientMessageSender;
    private final GameMoveSender gameMoveSender;

    public TrainController(
            TrainAssets trainAssets,
            CatSpriteLookup catSpriteLookup,
            int localPlayerId,
            Consumer<ClientMsg> clientMessageSender) {
        this(trainAssets, catSpriteLookup, localPlayerId, clientMessageSender, ignored -> {});
    }

    public TrainController(
            TrainAssets trainAssets,
            CatSpriteLookup catSpriteLookup,
            int localPlayerId,
            Consumer<ClientMsg> clientMessageSender,
            Consumer<Effect> effectPlayer) {
        this.effectPlayer = effectPlayer;
        this.clientMessageSender = clientMessageSender;
        gameMoveSender = new GameMoveSender(MiniGameType.TRAIN, clientMessageSender);
        trainView = new TrainView(
                trainAssets,
                catSpriteLookup,
                localPlayerId,
                trainState::findAll,
                trainState::passengersOf,
                trainState::localCount,
                this::remainingSeconds);
        log.info("열차 경기 화면 준비 완료 localPlayerId={}", localPlayerId);
    }

    @Override
    public JComponent view() {
        return trainView;
    }

    @Override
    public String windowTitle() {
        return "미니게임 · 열차 승객 세기";
    }

    @Override
    public void handleServerMessage(ServerMsg serverMsg) {
        switch (serverMsg) {
            case ServerMsg.GameMoveState movement -> trainState.moveAll(movement.players());
            case ServerMsg.Left left -> removeLeftPlayer(left);
            case ServerMsg.Start start -> startMatch(start);
            case ServerMsg.TrainPassengers trainPassengers -> placePassengers(trainPassengers);
            default -> {}
        }
    }

    private void removeLeftPlayer(ServerMsg.Left left) {
        trainState.removeByPlayerId(left.id());
        log.info(
                "열차 경기 참가자 퇴장 playerId={} remaining={}",
                left.id(),
                trainState.findAll().size());
    }

    private void startMatch(ServerMsg.Start start) {
        if (!trainState.start(start.players())) {
            log.debug("중복 START 무시");
            return;
        }
        trainState.startTimer(System.nanoTime());
        effectPlayer.accept(Effect.TRAIN_DOOR);
        gameMoveSender.activate();
        log.info("열차 경기 시작 상태 반영 participants={}", trainState.findAll());
    }

    private void placePassengers(ServerMsg.TrainPassengers trainPassengers) {
        trainState.placePassengers(trainPassengers.players());
        log.info("열차 승객 배치 반영 players={}", trainPassengers.players().size());
    }

    @Override
    public void onKeyPresses(List<Direction> presses) {
        if (!gameMoveSender.isActive()) return;

        int previousCount = trainState.localCount();
        // 0에서 ↓ 다음 ↑를 누르면 1이 되므로 같은 프레임 안에서도 순서를 지킨다.
        for (Direction direction : presses) {
            if (direction == Direction.UP) trainState.countUp();
            if (direction == Direction.DOWN) trainState.countDown();
        }
        int count = trainState.localCount();
        if (count == previousCount) return;
        clientMessageSender.accept(new ClientMsg.TrainCount(count));
        effectPlayer.accept(count > previousCount ? Effect.TRAIN_COUNT_UP : Effect.TRAIN_COUNT_DOWN);
    }

    @Override
    public void updateFrame(Set<Direction> pressed) {
        trainView.repaint();
    }

    private int remainingSeconds() {
        return trainState.remainingSeconds(System.nanoTime());
    }

    int localCount() {
        return trainState.localCount();
    }

    @Override
    public void sendPendingInput(Set<Direction> pressed) {
        gameMoveSender.sendIfChanged(pressed);
    }

    @Override
    public void deactivate() {
        gameMoveSender.deactivate();
    }
}
