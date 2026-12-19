package networkgame.client.view;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLayeredPane;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;

/** 화면 내용이 교체돼도 창 왼쪽 아래에 남는 소리 버튼. */
public final class MuteButton {
    private MuteButton() {}

    public static void install(JLayeredPane layers, boolean muted, Runnable toggle) {
        JToggleButton button = new JToggleButton(new SpeakerIcon(false), muted);
        button.setSelectedIcon(new SpeakerIcon(true));
        button.setFocusable(false);
        button.putClientProperty("JButton.buttonType", "roundRect");
        button.setBackground(new Color(255, 242, 206));
        button.setForeground(new Color(79, 47, 26));
        label(button);
        button.addActionListener(event -> {
            toggle.run();
            label(button);
        });
        button.registerKeyboardAction(
                event -> button.doClick(0),
                KeyStroke.getKeyStroke(KeyEvent.VK_M, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        layers.add(button, JLayeredPane.PALETTE_LAYER);
        position(layers, button);
        layers.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent event) {
                position(layers, button);
            }
        });
    }

    private static void position(JLayeredPane layers, JToggleButton button) {
        button.setBounds(16, layers.getHeight() - 60, 44, 44);
    }

    private static void label(JToggleButton button) {
        String text = button.isSelected() ? "소리 켜기" : "음소거";
        button.setToolTipText(text + " (M)");
        button.getAccessibleContext().setAccessibleName(text);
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
