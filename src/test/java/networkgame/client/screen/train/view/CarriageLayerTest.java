package networkgame.client.screen.train.view;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import networkgame.client.screen.train.view.assets.TrainAssets;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CarriageLayerTest {
    private final BufferedImage backgroundImage = new BufferedImage(80, 45, BufferedImage.TYPE_INT_RGB);
    private final Graphics2D cellGraphics = backgroundImage.createGraphics();
    private final CarriageLayer carriageLayer =
            new CarriageLayer(new TrainAssets(backgroundImage, backgroundImage, backgroundImage, List.of()));

    @AfterEach
    void disposeCell() {
        cellGraphics.dispose();
    }

    @Test
    @DisplayName("33ms 간격으로 카메라가 이동하면 16ms마다 그려도 중간에 배경을 캐시하지 않는다")
    void skipsCachingBetweenMovementUpdates() {
        // given
        int movementIntervalMillis = 33;
        int frameIntervalMillis = 16;
        List<Integer> cachedFrames = new ArrayList<>();

        // when
        for (int millis = 0; millis < 1_000; millis += frameIntervalMillis) {
            int cameraX = millis / movementIntervalMillis;
            prepareAt(cameraX, millis);
            if (carriageLayer.hasCachedBackground()) {
                cachedFrames.add(millis);
            }
        }

        // then
        assertThat(cachedFrames).isEmpty();
    }

    @Test
    @DisplayName("마지막 이동 후 100ms가 지나면 캐시하고 다시 움직이면 바로 버린다")
    void waitsFromLastCameraChangeAndInvalidatesOnMovement() {
        // given
        prepareAt(0, 0);
        prepareAt(10, 80);

        // when
        prepareAt(10, 179);
        boolean beforeSettling = carriageLayer.hasCachedBackground();
        prepareAt(10, 180);
        boolean afterSettling = carriageLayer.hasCachedBackground();
        prepareAt(11, 181);

        // then
        assertThat(beforeSettling).isFalse();
        assertThat(afterSettling).isTrue();
        assertThat(carriageLayer.hasCachedBackground()).isFalse();
    }

    @Test
    @DisplayName("카메라가 멈춰 있어도 화면 배율이 바뀌면 정지 시간을 다시 센다")
    void waitsAgainAfterScaleChange() {
        // given
        prepareAt(20, 0);
        prepareAt(20, 100);

        // when
        cellGraphics.scale(0.75, 0.75);
        prepareAt(20, 200);
        boolean onResize = carriageLayer.hasCachedBackground();
        prepareAt(20, 216);
        boolean nextFrame = carriageLayer.hasCachedBackground();
        prepareAt(20, 300);

        // then
        assertThat(onResize).isFalse();
        assertThat(nextFrame).isFalse();
        assertThat(carriageLayer.hasCachedBackground()).isTrue();
    }

    private void prepareAt(double cameraX, long millis) {
        carriageLayer.prepareBackgroundCache(cellGraphics, cameraX, TimeUnit.MILLISECONDS.toNanos(millis));
    }
}
