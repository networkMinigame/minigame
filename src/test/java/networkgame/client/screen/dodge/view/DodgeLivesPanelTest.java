package networkgame.client.screen.dodge.view;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Rectangle;
import java.util.List;
import networkgame.client.screen.dodge.model.DodgePlayer;
import networkgame.protocol.Direction;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DodgeLivesPanelTest {
    @ParameterizedTest
    @CsvSource({"0,false,false", "1,true,false", "2,false,true", "3,true,true"})
    @DisplayName("캐릭터 번호에 해당하는 모서리에 패널을 배치한다")
    void assignsCharacterToCorner(int character, boolean right, boolean bottom) {
        // given
        var players = List.of(player(character));

        // when
        Rectangle bounds = DodgeLivesPanel.layout(players, 800, 480).getFirst().bounds();

        // then
        assertThat(bounds.getCenterX() > 400).isEqualTo(right);
        assertThat(bounds.getCenterY() > 240).isEqualTo(bottom);
    }

    @ParameterizedTest
    @CsvSource({"800,480", "480,800", "800,800", "320,180"})
    @DisplayName("창 크기가 바뀌어도 모든 패널을 창 안에 배치한다")
    void fitsAllPanelsInWindow(int width, int height) {
        // given
        Rectangle window = new Rectangle(width, height);

        // when
        List<Rectangle> panels = panelBounds(width, height);

        // then
        assertThat(panels).hasSize(4).allMatch(window::contains);
    }

    @ParameterizedTest
    @CsvSource({"800,480", "480,800", "800,800", "320,180"})
    @DisplayName("창 크기가 바뀌어도 패널끼리 겹치지 않는다")
    void keepsPanelsApart(int width, int height) {
        // when
        List<Rectangle> panels = panelBounds(width, height);

        // then
        assertThat(panels).hasSize(4);
        for (int i = 0; i < panels.size(); i++) {
            Rectangle panel = panels.get(i);
            assertThat(panels.subList(i + 1, panels.size())).noneMatch(panel::intersects);
        }
    }

    private static List<Rectangle> panelBounds(int width, int height) {
        return DodgeLivesPanel.layout(List.of(player(2), player(0), player(3), player(1)), width, height).stream()
                .map(DodgeLivesPanel::bounds)
                .toList();
    }

    private static DodgePlayer player(int character) {
        return new DodgePlayer(character, "구름", character, 2, 2, Direction.DOWN);
    }
}
