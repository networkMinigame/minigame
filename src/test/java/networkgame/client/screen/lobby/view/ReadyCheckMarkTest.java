package networkgame.client.screen.lobby.view;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ReadyCheckMarkTest {
    @Test
    @DisplayName("준비 체크는 라벨 오른쪽 끝에서 간격만큼 떨어진 곳에 놓인다")
    void placedRightOfLabel() {
        // given
        int labelLeft = 100;
        int labelWidth = 80;

        // when
        ReadyCheckMark mark = ReadyCheckMark.rightOfLabel(labelLeft, 50, labelWidth, 30);

        // then
        assertThat(mark.circleLeft()).isEqualTo(labelLeft + labelWidth + ReadyCheckMark.GAP_FROM_LABEL);
    }

    @Test
    @DisplayName("준비 체크는 라벨과 세로 가운데가 맞는다")
    void centeredVerticallyOnLabel() {
        // given
        int labelTop = 50;
        int labelHeight = 30;

        // when
        ReadyCheckMark mark = ReadyCheckMark.rightOfLabel(100, labelTop, 80, labelHeight);

        // then
        assertThat(mark.circleTop() * 2 + mark.circleDiameter()).isEqualTo(labelTop * 2 + labelHeight);
    }

    @Test
    @DisplayName("체크 표시의 점은 모두 배경 원을 감싸는 사각형 안에 있다")
    void pointsInsideMark() {
        // given
        ReadyCheckMark mark = ReadyCheckMark.rightOfLabel(100, 50, 80, 30);

        // when
        List<Integer> strokeXs = IntStream.of(mark.checkStrokeXs()).boxed().toList();
        List<Integer> strokeYs = IntStream.of(mark.checkStrokeYs()).boxed().toList();

        // then
        assertThat(strokeXs)
                .allSatisfy(x -> assertThat(x).isBetween(mark.circleLeft(), mark.circleLeft() + mark.circleDiameter()));
        assertThat(strokeYs)
                .allSatisfy(y -> assertThat(y).isBetween(mark.circleTop(), mark.circleTop() + mark.circleDiameter()));
    }

    @Test
    @DisplayName("체크 표시는 가운데 점에서 아래로 꺾인다")
    void bendsDownAtMiddle() {
        // given
        ReadyCheckMark mark = ReadyCheckMark.rightOfLabel(100, 50, 80, 30);

        // when
        int[] strokeYs = mark.checkStrokeYs();

        // then
        assertThat(strokeYs[1]).isGreaterThan(strokeYs[0]).isGreaterThan(strokeYs[2]);
    }
}
