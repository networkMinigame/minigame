package networkgame.client.view;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class StaticBackgroundTest {
    @Test
    @DisplayName("같은 배경은 재사용하고 창 크기나 화면 배율이 바뀌면 다시 그린다")
    void redrawsOnlyWhenDimensionsChange() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            var background = new StaticBackground();
            var panel = new JPanel();
            panel.setSize(16, 16);
            var draws = new AtomicInteger();
            var screen = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB).createGraphics();
            try {
                // when
                background.paint(screen, panel, base -> draws.incrementAndGet());
                background.paint(screen, panel, base -> draws.incrementAndGet());
                panel.setSize(24, 16);
                background.paint(screen, panel, base -> draws.incrementAndGet());
                screen.scale(1.25, 1.25);
                background.paint(screen, panel, base -> draws.incrementAndGet());

                // then
                assertThat(draws.get()).isEqualTo(3);
            } finally {
                screen.dispose();
            }
        });
    }

    @Test
    @DisplayName("창 크기가 같아도 패널 배경색이 바뀌면 지도 밖 여백을 새 색으로 채운다")
    void repaintsMarginsWhenPanelColorChanges() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            var background = new StaticBackground();
            var panel = new JPanel();
            panel.setSize(16, 16);
            panel.setBackground(Color.BLACK);
            var image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB);
            var screen = image.createGraphics();
            try {
                background.paint(screen, panel, base -> base.fillRect(4, 4, 8, 8));

                // when
                panel.setBackground(Color.GREEN);
                background.paint(screen, panel, base -> base.fillRect(4, 4, 8, 8));

                // then
                assertThat(image.getRGB(0, 0)).isEqualTo(Color.GREEN.getRGB());
            } finally {
                screen.dispose();
            }
        });
    }
}
