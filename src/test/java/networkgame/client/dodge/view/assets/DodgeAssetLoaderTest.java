package networkgame.client.dodge.view.assets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.List;
import networkgame.protocol.Direction;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

class DodgeAssetLoaderTest {
    @Test
    @DisplayName("이미 읽은 경기장 객체를 복사하거나 다시 읽지 않고 그대로 사용한다")
    void reusesProvidedArena() throws IOException {
        // given
        BufferedImage arena = new BufferedImage(32, 18, BufferedImage.TYPE_INT_ARGB);

        // when
        DodgeAssets assets = DodgeAssetLoader.load(arena);

        // then
        assertThat(assets.arena()).isSameAs(arena);
        assertThat(assets.dogs().ready(Direction.DOWN)).isNotNull();
    }

    @Test
    @DisplayName("제공된 세 방향의 준비 그림과 달리기 세 프레임을 모두 읽는다")
    void loadsEveryProvidedFrame() throws IOException {
        // given
        List<Direction> directions = List.of(Direction.DOWN, Direction.LEFT, Direction.RIGHT);

        // when
        DogSprites sprites = DodgeAssetLoader.loadDogs("enemies/helmet-dog");

        // then
        for (Direction direction : directions) {
            assertThat(sprites.supports(direction)).isTrue();
            assertThat(sprites.ready(direction).getWidth()).isPositive();
            for (int frame = 0; frame < 3; frame++) {
                assertThat(sprites.runFrame(direction, frame).getHeight()).isPositive();
            }
        }
    }

    @Test
    @DisplayName("달리기 마지막 프레임 다음에는 첫 프레임을 반복한다")
    void repeatsRunningFrames() throws IOException {
        // given
        DogSprites sprites = DodgeAssetLoader.loadDogs("enemies/helmet-dog");

        // when
        BufferedImage repeated = sprites.runFrame(Direction.RIGHT, 3);

        // then
        assertThat(repeated).isSameAs(sprites.runFrame(Direction.RIGHT, 0));
    }

    @Test
    @DisplayName("위쪽 그림이 없으면 다른 방향 그림으로 조용히 대체하지 않는다")
    void rejectsUnsupportedDirection() throws IOException {
        // given
        DogSprites sprites = DodgeAssetLoader.loadDogs("enemies/helmet-dog");

        // when
        Throwable thrown = catchThrowable(() -> sprites.ready(Direction.UP));

        // then
        assertThat(sprites.supports(Direction.UP)).isFalse();
        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("UP");
    }

    @Test
    @DisplayName("누락된 파일 경로와 예외 원인을 ERROR 로그에 남기고 실패를 전달한다")
    void logsMissingAssetPathAndCause() {
        // given
        Logger logger = (Logger) LoggerFactory.getLogger(DodgeAssetLoader.class);
        ListAppender<ILoggingEvent> captured = new ListAppender<>();
        captured.start();
        logger.addAppender(captured);
        String directory = "missing/helmet-dog";
        Throwable thrown;
        try {
            // when
            thrown = catchThrowable(() -> DodgeAssetLoader.loadDogs(directory));
        } finally {
            logger.detachAppender(captured);
            captured.stop();
        }

        // then
        assertThat(thrown)
                .isInstanceOf(IOException.class)
                .hasMessageContaining("missing/helmet-dog/dog_ready_down_01.png");
        assertThat(captured.list).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.ERROR);
            assertThat(event.getFormattedMessage())
                    .contains("강아지 에셋 로딩 실패", "path=missing/helmet-dog/dog_ready_down_01.png");
            assertThat(event.getThrowableProxy()).isNotNull();
            assertThat(event.getThrowableProxy().getClassName()).isEqualTo(IOException.class.getName());
            assertThat(event.getThrowableProxy().getMessage()).isEqualTo(thrown.getMessage());
        });
    }
}
