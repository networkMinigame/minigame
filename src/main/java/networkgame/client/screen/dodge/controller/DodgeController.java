package networkgame.client.screen.dodge.controller;

import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import javax.swing.JComponent;
import networkgame.client.audio.SoundPlayer.Effect;
import networkgame.client.controller.ScreenController;
import networkgame.client.input.GameMoveSender;
import networkgame.client.screen.dodge.model.DodgePlayer;
import networkgame.client.screen.dodge.model.DodgeState;
import networkgame.client.screen.dodge.view.DodgeView;
import networkgame.client.screen.dodge.view.assets.DodgeAssets;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.DogState;
import networkgame.protocol.GamePlayerState;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.ServerMsg;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class DodgeController implements ScreenController {
    private static final Logger log = LoggerFactory.getLogger(DodgeController.class);
    private final DodgeState dodgeState = new DodgeState();
    private final DodgeView dodgeView;
    private final int localPlayerId;
    private final Consumer<Effect> effectPlayer;
    private final GameMoveSender gameMoveSender;
    private boolean warnedAboutUp;

    public DodgeController(
            DodgeAssets dodgeAssets,
            BiFunction<Integer, Direction, BufferedImage> catSprite,
            Consumer<ClientMsg> send) {
        this(dodgeAssets, catSprite, send, -1, ignored -> {});
    }

    public DodgeController(
            DodgeAssets dodgeAssets,
            BiFunction<Integer, Direction, BufferedImage> catSprite,
            Consumer<ClientMsg> send,
            int localPlayerId,
            Consumer<Effect> effectPlayer) {
        this.localPlayerId = localPlayerId;
        this.effectPlayer = effectPlayer;
        gameMoveSender = new GameMoveSender(MiniGameType.DODGE, send);
        dodgeView = new DodgeView(dodgeState::players, dodgeState::dogs, dodgeAssets, catSprite);
        log.info("경기 화면 준비 완료");
    }

    @Override
    public JComponent view() {
        return dodgeView;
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
                updateDogs(wave.dogs());
            }
            case ServerMsg.GameMoveState snapshot -> updatePlayers(snapshot.players());
            case ServerMsg.Left left -> {
                dodgeState.removeByPlayerId(left.id());
                log.info(
                        "경기 참가자 퇴장 playerId={} remaining={}",
                        left.id(),
                        dodgeState.players().size());
            }
            case ServerMsg.Start start -> {
                if (dodgeState.start(start.players())) {
                    gameMoveSender.activate();
                    log.info("경기 시작 상태 반영 participants={}", dodgeState.players());
                } else {
                    log.debug("중복 START 무시");
                }
            }
            default -> {}
        }
    }

    private void updateDogs(List<DogState> dogs) {
        List<DogState> previous = dodgeState.dogs();
        dodgeState.replaceDogs(dogs);
        if (!gameMoveSender.isActive()) return;
        if (enteredPhase(previous, dogs, DogState.Phase.WARNING)) effectPlayer.accept(Effect.DOG_WARNING);
        if (enteredPhase(previous, dogs, DogState.Phase.CHARGING)) effectPlayer.accept(Effect.CHARGE);
    }

    // 같은 프레임에 함께 등장한 여러 마리는 단계별로 한 번만 알린다.
    private static boolean enteredPhase(List<DogState> previous, List<DogState> dogs, DogState.Phase phase) {
        for (DogState dog : dogs) {
            if (dog.phase() != phase) continue;
            boolean unchanged = previous.stream().anyMatch(old -> old.id() == dog.id() && old.phase() == phase);
            if (!unchanged) return true;
        }
        return false;
    }

    private void updatePlayers(List<GamePlayerState> players) {
        DodgePlayer before = dodgeState.findPlayer(localPlayerId);
        dodgeState.applyPlayerStates(players);
        if (!gameMoveSender.isActive() || before == null) return;
        DodgePlayer after = dodgeState.findPlayer(localPlayerId);
        if (after.lives() < before.lives()) effectPlayer.accept(after.lives() == 0 ? Effect.OUT : Effect.HIT);
    }

    @Override
    public void updateFrame(Set<Direction> pressed) {
        dodgeView.repaint();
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
