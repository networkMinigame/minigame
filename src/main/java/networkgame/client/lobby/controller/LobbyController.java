package networkgame.client.lobby.controller;

import java.awt.BorderLayout;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import networkgame.client.controller.ScreenController;
import networkgame.client.lobby.model.LobbyMovement;
import networkgame.client.lobby.model.LobbyState;
import networkgame.client.lobby.model.Player;
import networkgame.client.lobby.view.LobbyView;
import networkgame.client.lobby.view.assets.LobbyAssets;
import networkgame.lobby.LobbyWalkArea;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.PlayerInfo;
import networkgame.protocol.ServerMsg;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class LobbyController implements ScreenController {
    private static final Logger log = LoggerFactory.getLogger(LobbyController.class);
    private final LobbyState state = new LobbyState();
    private final LobbyMovement movement;
    private final MoveSender moveSender;
    private final GameStart gameStart;
    private final LobbyView lobby;
    private final JPanel content = new JPanel(new BorderLayout());
    private String windowTitle = "미니게임 · 로비";
    private final JButton startButton = new JButton("게임 시작");

    public LobbyController(LobbyAssets assets, LobbyWalkArea walkArea, Consumer<ClientMsg> send) {
        movement = new LobbyMovement(walkArea);
        moveSender = new MoveSender(send);
        gameStart = new GameStart(send, this::prepareArena);
        lobby = new LobbyView(state::findAll, assets);
        content.add(lobby, BorderLayout.CENTER);
        content.add(startButton, BorderLayout.SOUTH);
        startButton.setEnabled(false);
        startButton.setFocusable(false);
        startButton.addActionListener(event -> {
            log.info("게임 시작 요청 전송");
            send.accept(new ClientMsg.StartRequest());
        });
    }

    @Override
    public JComponent view() {
        return content;
    }

    @Override
    public String windowTitle() {
        return windowTitle;
    }

    @Override
    public void handle(ServerMsg serverMsg) {
        switch (serverMsg) {
            case ServerMsg.Welcome(int id, List<PlayerInfo> players) -> {
                state.welcome(id, players);
                startButton.setEnabled(true);
            }
            case ServerMsg.Joined joined -> state.save(Player.from(joined.player()));
            case ServerMsg.Left left -> state.removeByPlayerId(left.id());
            case ServerMsg.Moved moved ->
                state.moveRemote(moved.id(), moved.x(), moved.y(), moved.direction(), nowMillis());
            case ServerMsg.LoadGame load -> gameStart.load(load.loadingId());
            case ServerMsg.Start start -> {
                gameStart.start();
                startButton.setEnabled(false);
                startButton.setText("어깨빵 피하기");
                windowTitle = "미니게임 · 어깨빵 피하기";
                log.info("기존 경기장 배경 전환");
            }
            default -> {}
        }
    }

    @Override
    public void updateFrame(Set<Direction> pressed) {
        Player player = state.findLocalPlayer();
        if (player != null && gameStart.canMove()) {
            state.save(movement.moveOneFrame(player, pressed));
        }
        state.stopIdleRemotePlayers(nowMillis());
        lobby.renderFrame();
    }

    @Override
    public void sendPendingInput() {
        Player localPlayer = state.findLocalPlayer();
        if (localPlayer != null && gameStart.canMove()) {
            moveSender.sendIfChanged(localPlayer);
        }
    }

    @Override
    public void deactivate() {
        startButton.setEnabled(false);
    }

    private void prepareArena() {
        startButton.setEnabled(false);
        lobby.showArena();
    }

    private static long nowMillis() {
        return System.nanoTime() / 1_000_000;
    }
}
