package networkgame.client.minigame.train.view;

import javax.swing.*;
import networkgame.client.minigame.train.view.assets.ButtonImages;

/** 기본·마우스 올림·누름 그림 세 장으로 그리는 버튼. */
final class ImageButtons {

    private ImageButtons() {}

    // 버튼이 포커스를 가져가면 Space·Enter가 버튼을 눌러 버리고, 이후 게임 키 입력도 버튼으로 간다.
    static JButton create(ButtonImages images, Runnable onClick) {
        JButton button = new JButton(new ImageIcon(images.normal()));
        button.setRolloverIcon(new ImageIcon(images.hover()));
        button.setPressedIcon(new ImageIcon(images.pressed()));

        // 그림이 버튼 전체라서 laf이 그리는 배경, 테두리, 여백을 끕니다.
        button.setContentAreaFilled(false);
        button.setBorder(BorderFactory.createEmptyBorder());
        button.setFocusable(false);
        button.addActionListener(e -> onClick.run());
        return button;
    }
}
