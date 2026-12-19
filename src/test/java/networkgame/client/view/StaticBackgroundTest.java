package networkgame.client.view;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class StaticBackgroundTest {
    @Test
    @DisplayName("같은 크기의 배경은 재사용하고 크기나 배율이 바뀌면 다시 그린다")
    void redrawsOnlyWhenDimensionsChange() {
        // given
        var background = new StaticBackground();
        var draws = new AtomicInteger();
        var screen = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB).createGraphics();
        try {
            // when
            background.paint(screen, 16, 16, base -> draws.incrementAndGet());
            background.paint(screen, 16, 16, base -> draws.incrementAndGet());
            background.paint(screen, 24, 16, base -> draws.incrementAndGet());
            screen.scale(1.25, 1.25);
            background.paint(screen, 24, 16, base -> draws.incrementAndGet());

            // then
            assertThat(draws.get()).isEqualTo(3);
        } finally {
            screen.dispose();
        }
    }
}
