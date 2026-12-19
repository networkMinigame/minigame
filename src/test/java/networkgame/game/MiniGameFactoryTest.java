package networkgame.game;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import networkgame.protocol.MiniGameType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MiniGameFactoryTest {
    @ParameterizedTest(name = "{0}명")
    @ValueSource(ints = {2, 3, 4})
    @DisplayName("2~4명이면 선언 순서대로 돌진 피하기와 열차가 후보에 들어간다")
    void returnsSupportedTypesInOrder(int playerCount) {
        // when
        List<MiniGameType> candidates = MiniGameFactory.startableTypes(playerCount);

        // then
        assertThat(candidates).containsExactly(MiniGameType.DODGE, MiniGameType.TRAIN);
    }

    @ParameterizedTest(name = "{0}명")
    @ValueSource(ints = {0, 1, 5})
    @DisplayName("지원 범위 밖에서는 시작할 수 있는 경기가 없다")
    void excludesUnsupportedPlayerCount(int playerCount) {
        // when
        List<MiniGameType> candidates = MiniGameFactory.startableTypes(playerCount);

        // then
        assertThat(candidates).isEmpty();
    }
}
