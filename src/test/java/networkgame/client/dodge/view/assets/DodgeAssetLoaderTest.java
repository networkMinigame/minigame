package networkgame.client.dodge.view.assets;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.List;
import networkgame.protocol.Direction;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DodgeAssetLoaderTest {
    @Test
    @DisplayName("경기장과 사용하기로 한 세 방향의 강아지 모든 자세를 함께 준비한다")
    void loadsArenaAndDogs() throws IOException {
        // given
        List<Direction> directions = List.of(Direction.DOWN, Direction.LEFT, Direction.RIGHT);

        // when
        DodgeAssets assets = DodgeAssetLoader.load();

        // then
        assertThat(assets.arena().getWidth()).isPositive();
        assertThat(assets.arena().getHeight()).isPositive();
        for (Direction direction : directions) {
            assertThat(assets.dogs().ready(direction)).isNotNull();
            for (int frame = 0; frame < 3; frame++) {
                assertThat(assets.dogs().runFrame(direction, frame)).isNotNull();
            }
        }
    }
}
