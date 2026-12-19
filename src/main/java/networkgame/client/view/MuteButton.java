package networkgame.client.view;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.KeyEvent;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;

/** Esc 창에서 소리 상태를 보여 주고 마우스와 M 키로 전환한다. */
public final class MuteButton {
    private MuteButton() {}

    public static JToggleButton create(boolean muted, Runnable toggle) {
        JToggleButton button = new JToggleButton(new SpeakerIcon(false), muted);
        button.setSelectedIcon(new SpeakerIcon(true));
        button.setFocusable(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setFont(button.getFont().deriveFont(Font.BOLD, 14f));
        button.putClientProperty("JButton.buttonType", "roundRect");
        button.putClientProperty(
                "FlatLaf.style",
                "borderColor: #C19558; hoverBorderColor: #92561F; selectedBackground: #E4C295; selectedForeground: #683912");
        button.setBackground(new Color(255, 240, 204));
        button.setForeground(new Color(92, 51, 20));
        label(button);
        button.addActionListener(event -> {
            toggle.run();
            label(button);
        });
        bindShortcut(button, () -> button.doClick(0));
        return button;
    }

    /** 키를 누르고 있어도 한 번만 바뀌도록 뗄 때 처리한다. */
    public static void bindShortcut(JComponent component, Runnable toggle) {
        component.registerKeyboardAction(
                event -> toggle.run(),
                KeyStroke.getKeyStroke(KeyEvent.VK_M, 0, true),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    private static void label(JToggleButton button) {
        button.setText(button.isSelected() ? "소리 꺼짐   M" : "소리 켜짐   M");
        String action = button.isSelected() ? "소리 켜기" : "음소거";
        button.setToolTipText(action + " (M)");
        button.getAccessibleContext().setAccessibleName(action);
    }

    private record SpeakerIcon(boolean muted) implements Icon {
        @Override
        public int getIconWidth() {
            return 24;
        }

        @Override
        public int getIconHeight() {
            return 24;
        }

        @Override
        public void paintIcon(Component component, Graphics graphics, int x, int y) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.translate(x, y);
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(component.getForeground());
                g.fillPolygon(new int[] {2, 6, 11, 11, 6, 2}, new int[] {8, 8, 4, 20, 16, 16}, 6);
                g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                if (muted) {
                    g.drawLine(15, 9, 21, 15);
                    g.drawLine(15, 15, 21, 9);
                } else {
                    g.drawArc(8, 7, 9, 10, -50, 100);
                    g.drawArc(5, 3, 16, 18, -50, 100);
                }
            } finally {
                g.dispose();
            }
        }
    }
}
