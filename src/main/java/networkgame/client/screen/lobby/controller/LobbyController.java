package networkgame.client.screen.lobby.controller;

import java.awt.BorderLayout;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import javax.swing.JComponent;
import javax.swing.JPanel;
import networkgame.client.assets.CatAssets;
import networkgame.client.audio.SoundPlayer.Effect;
import networkgame.client.controller.ScreenController;
import networkgame.client.screen.lobby.model.LobbyMovement;
import networkgame.client.screen.lobby.model.LobbyState;
import networkgame.client.screen.lobby.model.Player;
import networkgame.client.screen.lobby.view.LobbyButtons;
import networkgame.client.screen.lobby.view.LobbyView;
import networkgame.client.screen.lobby.view.assets.LobbyAssets;
import networkgame.lobby.LobbyWalkArea;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.PlayerInfo;
import networkgame.protocol.ServerMsg;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class LobbyController implements ScreenController {
    private static final Logger log = LoggerFactory.getLogger(LobbyController.class);
    private final Consumer<ClientMsg> clientMessageSender;
    private final Consumer<Effect> effectPlayer;
    private boolean readySynced;
    private final LobbyState lobbyState = new LobbyState();
    private final LobbyMovement lobbyMovement;
    private final MoveSender moveSender;
    // 비활성화된 뒤에는 READY_STATE가 와도 버튼을 다시 보이지 않는다. 로딩 취소로 돌아오면 다시 켠다.
    private boolean inputEnabled = true;
    private final LobbyView lobbyView;
    private final JPanel contentPanel = new JPanel(new BorderLayout());
    private final LobbyButtons lobbyButtons;
    // 마지막으로 보낸 READY의 값. 서버는 내 READY를 보낸 순서대로 처리하므로 내 준비 상태는 결국 이 값이 된다.
    // READY_STATE는 다른 참가자의 변경이나 앞선 요청의 응답일 수 있어서 이 값을 지우지 않는다. 보낸 적이 없거나 로딩이 취소된 뒤면 null이다.
    private Boolean requestedReady;

    public LobbyController(
            LobbyAssets lobbyAssets,
            CatAssets catAssets,
            LobbyWalkArea lobbyWalkArea,
            Consumer<ClientMsg> clientMessageSender,
            Consumer<Effect> effectPlayer) {
        this.effectPlayer = effectPlayer;
        this.clientMessageSender = clientMessageSender;
        lobbyMovement = new LobbyMovement(lobbyWalkArea);
        moveSender = new MoveSender(clientMessageSender);
        lobbyView = new LobbyView(lobbyState::findAll, lobbyAssets, catAssets);
        contentPanel.add(lobbyView, BorderLayout.CENTER);
        lobbyButtons = new LobbyButtons(lobbyAssets, this::requestReadyToggle, this::requestStart);
        // 버튼을 지도 위 오른쪽 아래에 올린다. 지도 아래에 따로 띠를 두지 않는다.
        lobbyView.setLayout(new BorderLayout());
        lobbyView.add(lobbyButtons.view(), BorderLayout.SOUTH);
    }

    @Override
    public JComponent view() {
        return contentPanel;
    }

    @Override
    public String windowTitle() {
        return "미니게임 · 로비";
    }

    @Override
    public void handleServerMessage(ServerMsg serverMsg) {
        switch (serverMsg) {
            case ServerMsg.Welcome(int id, List<PlayerInfo> players) -> {
                lobbyState.welcome(id, players);
                Player local = lobbyState.findLocalPlayer();
                if (local != null) {
                    log.info("로비 입장 playerId={} assignedCharacter={}", id, local.character());
                }
                readySynced = false;
            }
            case ServerMsg.Joined joined -> lobbyState.save(Player.from(joined.player()));
            case ServerMsg.Left left -> lobbyState.removeByPlayerId(left.id());
            case ServerMsg.ReadyState(int hostId, List<Integer> readyIds) -> {
                lobbyState.changeHost(hostId);
                updateReady(readyIds);
                refreshButtons();
            }
            case ServerMsg.Moved moved ->
                lobbyState.moveRemote(moved.id(), moved.x(), moved.y(), moved.direction(), nowMillis());
            case ServerMsg.LoadingCancelled cancelled -> {
                // 버튼은 서버가 곧이어 보내는 READY_STATE로 다시 보인다.
                inputEnabled = true;
                // 서버가 방장을 뺀 참가자의 준비를 풀었으므로 마지막으로 보낸 값은 더 이상 맞지 않는다.
                requestedReady = null;
                // 로딩 직전에 보낸 MOVE는 서버에서 이미 무시했을 수 있다.
                moveSender.reset();
                log.info("로딩 취소 후 이동 전송 기록 초기화 loadingId={} localPlayerId={}", cancelled.loadingId(), localPlayerId());
            }
            case ServerMsg.LobbyReturned returned -> resumeLobby(returned.players());
            default -> {}
        }
    }

    private void updateReady(List<Integer> readyIds) {
        Player before = lobbyState.findLocalPlayer();
        lobbyState.updateReady(readyIds);
        Player after = lobbyState.findLocalPlayer();
        if (readySynced && before != null && after != null && before.ready() != after.ready()) {
            effectPlayer.accept(after.ready() ? Effect.READY : Effect.CANCEL_READY);
        }
        readySynced = after != null;
    }

    private void resumeLobby(List<PlayerInfo> players) {
        lobbyState.resetPlayers(players);
        moveSender.reset();
        requestedReady = null;
        inputEnabled = true;
    }

    @Override
    public void updateFrame(Set<Direction> pressed) {
        Player player = lobbyState.findLocalPlayer();
        if (player != null && inputEnabled) {
            lobbyState.save(lobbyMovement.moveOneFrame(player, pressed));
        }
        lobbyState.stopIdleRemotePlayers(nowMillis());
        lobbyView.renderFrame();
    }

    @Override
    public void sendPendingInput(Set<Direction> pressed) {
        Player localPlayer = lobbyState.findLocalPlayer();
        if (localPlayer != null && inputEnabled) {
            moveSender.sendIfChanged(localPlayer);
        }
    }

    @Override
    public void deactivate() {
        readySynced = false;
        inputEnabled = false;
        lobbyButtons.hide();
    }

    public int localPlayerId() {
        return lobbyState.localPlayerId();
    }

    private void requestStart() {
        effectPlayer.accept(Effect.WOOD_CLICK);
        log.info("게임 시작 요청 전송");
        clientMessageSender.accept(new ClientMsg.StartRequest());
    }

    /** 내 준비 상태의 반대를 요청한다. 보낸 적이 있으면 마지막으로 보낸 값의 반대를 보낸다. 바뀐 결과는 READY_STATE로 받는다. */
    private void requestReadyToggle() {
        Player localPlayer = lobbyState.findLocalPlayer();
        if (localPlayer == null) {
            return;
        }
        effectPlayer.accept(Effect.WOOD_CLICK);
        requestedReady = !displayedReady(localPlayer);
        clientMessageSender.accept(new ClientMsg.Ready(requestedReady));
    }

    /** 받은 READY_STATE로 방장에게는 게임 시작, 나머지에게는 준비 버튼을 보인다. */
    private void refreshButtons() {
        if (!inputEnabled) {
            return;
        }
        if (lobbyState.isLocalHost()) {
            lobbyButtons.showStart(lobbyState.canEnableStartButton());
            return;
        }
        Player localPlayer = lobbyState.findLocalPlayer();
        if (localPlayer == null) {
            lobbyButtons.hide();
            return;
        }
        lobbyButtons.showReady(displayedReady(localPlayer));
    }

    private boolean displayedReady(Player localPlayer) {
        // 다른 참가자의 READY_STATE가 먼저 와도 내가 방금 누른 상태로 다음 클릭을 계산한다.
        return requestedReady != null ? requestedReady : localPlayer.ready();
    }

    private static long nowMillis() {
        return System.nanoTime() / 1_000_000;
    }
}
