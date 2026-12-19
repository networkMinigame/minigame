package networkgame.client.assets;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import networkgame.protocol.Direction;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CatAssetsTest {
    @Test
    @DisplayName("리소스에서 고양이 4마리의 모든 방향 서 있는 그림과 걷기 그림을 읽는다")
    void loadsEveryCatInEveryDirection() throws IOException {
        // given
        int catCount = 4;

        // when
        CatAssets cats = CatAssets.load();

        // then
        for (int character = 0; character < catCount; character++) {
            for (Direction direction : Direction.values()) {
                assertThat(cats.sprite(character, direction, false, 0)).isNotNull();
                assertThat(cats.sprite(character, direction, true, 15)).isNotNull();
            }
        }
    }
}
