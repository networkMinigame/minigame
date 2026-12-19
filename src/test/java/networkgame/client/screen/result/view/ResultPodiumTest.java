package networkgame.client.screen.result.view;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import networkgame.client.screen.result.model.ResultEntry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ResultPodiumTest {
    @Test
    @DisplayName("네 명의 단독 순위를 왼쪽부터 2위, 1위, 3위, 4위 순으로 배치한다")
    void placesFourParticipantsInPodiumOrder() {
        // given
        ResultEntry first = new ResultEntry("구름", 0, 1);
        ResultEntry second = new ResultEntry("모카", 1, 2);
        ResultEntry third = new ResultEntry("나비", 2, 3);
        ResultEntry fourth = new ResultEntry("두부", 3, 4);

        // when
        List<ResultEntry> ordered = ResultPodium.inDisplayOrder(List.of(fourth, second, first, third));

        // then
        assertThat(ordered).containsExactly(second, first, third, fourth);
    }

    @Test
    @DisplayName("1위 단상이 가장 높고 2위부터 4위까지 차례로 낮아진다")
    void decreasesStepHeightFromFirstToFourthPlace() {
        // when
        int firstHeight = ResultPodium.stepHeight(1);
        int secondHeight = ResultPodium.stepHeight(2);
        int thirdHeight = ResultPodium.stepHeight(3);
        int fourthHeight = ResultPodium.stepHeight(4);

        // then
        assertThat(firstHeight).isGreaterThan(secondHeight);
        assertThat(secondHeight).isGreaterThan(thirdHeight);
        assertThat(thirdHeight).isGreaterThan(fourthHeight);
    }

    @Test
    @DisplayName("두 명만 참가하면 2위와 1위 단상만 배치한다")
    void usesOnlyOccupiedSteps() {
        // given
        List<ResultEntry> results = List.of(new ResultEntry("구름", 0, 1), new ResultEntry("모카", 1, 2));

        // when
        List<ResultEntry> ordered = ResultPodium.inDisplayOrder(results);

        // then
        assertThat(ordered).extracting(ResultEntry::rank).containsExactly(2, 1);
    }

    @Test
    @DisplayName("공동 1위는 서버 순서를 유지하고 다음 참가자의 순위를 바꾸지 않는다")
    void keepsServerOrderWithinTies() {
        // given
        ResultEntry first = new ResultEntry("모카", 1, 1);
        ResultEntry tiedFirst = new ResultEntry("구름", 0, 1);
        ResultEntry third = new ResultEntry("나비", 2, 3);

        // when
        List<ResultEntry> ordered = ResultPodium.inDisplayOrder(List.of(third, first, tiedFirst));

        // then
        assertThat(ordered).containsExactly(first, tiedFirst, third);
    }
}
