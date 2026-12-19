package networkgame.client.screen.lobby.view;

import java.awt.FlowLayout;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import networkgame.client.assets.ButtonImages;
import networkgame.client.screen.lobby.view.assets.LobbyAssets;

/**
 * 로비 지도 오른쪽 아래에 올리는 버튼 자리. 방장에게는 게임 시작, 나머지 참가자에게는 준비 버튼 하나만 보인다.
 * <p>EDT에서만 부른다. 누를 때 할 일은 생성할 때 받는다.
 */
public final class LobbyButtons {
    // 버튼과 창 가장자리 사이 여백.
    private static final int MARGIN = 16;

    private final JPanel panel = new JPanel(new FlowLayout(FlowLayout.RIGHT, MARGIN, MARGIN));
    private final JButton readyButton;
    private final JButton startButton;
    private final Icon readyNormal;
    private final Icon readyHover;
    private final Icon readyPressed;

    public LobbyButtons(LobbyAssets assets, Runnable onReady, Runnable onStart) {
        ButtonImages ready = assets.readyButton();
        readyNormal = new ImageIcon(ready.normal());
        readyHover = new ImageIcon(ready.hover());
        readyPressed = new ImageIcon(ready.pressed());
        readyButton = imageButton(ready, () -> {
            holdReadyPressed();
            onReady.run();
        });
        startButton = imageButton(assets.startButton(), onStart);
        startButton.setDisabledIcon(new ImageIcon(assets.startButtonDisabled()));
        // 배경을 칠하지 않아 버튼 뒤로 지도가 보인다.
        panel.setOpaque(false);
        panel.add(readyButton);
        panel.add(startButton);
        hide();
    }

    public JComponent view() {
        return panel;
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
        readyButton.setIcon(ready ? readyPressed : readyNormal);
        readyButton.setRolloverIcon(ready ? readyPressed : readyHover);
    }

    // 손을 뗀 뒤 READY_STATE가 올 때까지 마우스를 올린 그림이 잠깐 보여 번쩍인다. 응답이 오면 showReady가 다시 정한다.
    private void holdReadyPressed() {
        readyButton.setIcon(readyPressed);
        readyButton.setRolloverIcon(readyPressed);
    }

    /** 두 버튼을 모두 숨긴다. 방장을 알기 전이나 경기 화면으로 넘어갈 때 부른다. */
    public void hide() {
        readyButton.setVisible(false);
        startButton.setVisible(false);
    }

    // 버튼이 포커스를 가져가면 Space·Enter가 버튼을 눌러 버리고, 방향키 입력도 버튼으로 간다.
    private static JButton imageButton(ButtonImages images, Runnable onClick) {
        JButton button = new JButton(new ImageIcon(images.normal()));
        button.setRolloverIcon(new ImageIcon(images.hover()));
        button.setPressedIcon(new ImageIcon(images.pressed()));
        button.setContentAreaFilled(false);
        button.setBorder(BorderFactory.createEmptyBorder());
        button.setFocusable(false);
        button.addActionListener(event -> onClick.run());
        return button;
    }
}
