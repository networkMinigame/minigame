package networkgame.client.screen.lobby.view;

import java.awt.FlowLayout;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import networkgame.client.assets.ButtonImages;
import networkgame.client.screen.lobby.view.assets.LobbyAssets;
import networkgame.client.view.ImageButtons;

/**
 * 로비 지도 오른쪽 아래에 올리는 버튼 자리. 방장에게는 게임 시작, 나머지 참가자에게는 준비 버튼 하나만 보인다.
 * <p>EDT에서만 부른다. 누를 때 할 일은 생성할 때 받는다.
 */
public final class LobbyButtons {
    // 버튼과 창 가장자리 사이 여백.
    private static final int MARGIN = 16;

    private final JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, MARGIN, MARGIN));
    private final JButton readyButton;
    private final JButton startButton;
    private final Icon readyNormalIcon;
    private final Icon readyHoverIcon;
    private final Icon readyPressedIcon;

    public LobbyButtons(LobbyAssets assets, Runnable onReady, Runnable onStart) {
        ButtonImages ready = assets.readyButton();
        readyNormalIcon = new ImageIcon(ready.normal());
        readyHoverIcon = new ImageIcon(ready.hover());
        readyPressedIcon = new ImageIcon(ready.pressed());
        readyButton = ImageButtons.create(ready, () -> {
            holdReadyPressed();
            onReady.run();
        });
        startButton = ImageButtons.create(assets.startButton(), onStart);
        startButton.setDisabledIcon(new ImageIcon(assets.startButtonDisabled()));
        // 배경을 칠하지 않아 버튼 뒤로 지도가 보인다.
        buttonPanel.setOpaque(false);
        buttonPanel.add(readyButton);
        buttonPanel.add(startButton);
        hide();
    }

    public JComponent view() {
        return buttonPanel;
    }

    /** 방장 화면. {@code enabled}가 {@code false}면 회색 그림으로 보이고 눌리지 않는다. */
    public void showStart(boolean enabled) {
        readyButton.setVisible(false);
        startButton.setVisible(true);
        startButton.setEnabled(enabled);
    }

    /** 참가자 화면. 준비한 동안은 마우스를 올려도 눌린 그림을 유지한다. */
    public void showReady(boolean ready) {
        startButton.setVisible(false);
        readyButton.setVisible(true);
        readyButton.setIcon(ready ? readyPressedIcon : readyNormalIcon);
        readyButton.setRolloverIcon(ready ? readyPressedIcon : readyHoverIcon);
    }

    // 손을 뗀 뒤 READY_STATE가 올 때까지 마우스를 올린 그림이 잠깐 보여 번쩍인다. 응답이 오면 showReady가 다시 정한다.
    private void holdReadyPressed() {
        readyButton.setIcon(readyPressedIcon);
        readyButton.setRolloverIcon(readyPressedIcon);
    }

    /** 두 버튼을 모두 숨긴다. 방장을 알기 전이나 경기 화면으로 넘어갈 때 부른다. */
    public void hide() {
        readyButton.setVisible(false);
        startButton.setVisible(false);
    }
}
