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
    private boolean inputEnabled = true;
    private final LobbyView lobby;
    private final JPanel content = new JPanel(new BorderLayout());
    private final JButton startButton = new JButton("게임 시작");

    public LobbyController(LobbyAssets assets, LobbyWalkArea walkArea, Consumer<ClientMsg> send) {
        movement = new LobbyMovement(walkArea);
        moveSender = new MoveSender(send);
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
        return "미니게임 · 로비";
    }

    @Override
    public void handleServerMessage(ServerMsg serverMsg) {
        switch (serverMsg) {
            case ServerMsg.Welcome(int id, List<PlayerInfo> players) -> {
                state.welcome(id, players);
                startButton.setEnabled(true);
            }
            case ServerMsg.Joined joined -> state.save(Player.from(joined.player()));
            case ServerMsg.Left left -> state.removeByPlayerId(left.id());
            case ServerMsg.Moved moved ->
                state.moveRemote(moved.id(), moved.x(), moved.y(), moved.direction(), nowMillis());
            case ServerMsg.LoadingCancelled cancelled -> {
                inputEnabled = true;
                startButton.setEnabled(true);
                log.info("로딩 취소 후 로비 입력 재개 loadingId={}", cancelled.loadingId());
            }
            default -> {}
        }
    }

    @Override
    public void updateFrame(Set<Direction> pressed) {
        Player player = state.findLocalPlayer();
        if (player != null && inputEnabled) {
            state.save(movement.moveOneFrame(player, pressed));
        }
        state.stopIdleRemotePlayers(nowMillis());
        lobby.renderFrame();
    }

    @Override
    public void sendPendingInput() {
        Player localPlayer = state.findLocalPlayer();
        if (localPlayer != null && inputEnabled) {
            moveSender.sendIfChanged(localPlayer);
        }
    }

    @Override
    public void deactivate() {
        inputEnabled = false;
        startButton.setEnabled(false);
    }

    private static long nowMillis() {
        return System.nanoTime() / 1_000_000;
    }
}
