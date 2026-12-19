package networkgame.client.screen.lobby.view;

import java.util.List;
import java.util.function.ToDoubleFunction;

record ReadyCheckMark(int circleLeft, int circleTop, int circleDiameter) {
    static final int CIRCLE_DIAMETER = 22;
    static final int GAP_FROM_LABEL = 4;

    private static final StrokeRatio STROKE_START = new StrokeRatio(0.25, 0.52);
    private static final StrokeRatio STROKE_BEND = new StrokeRatio(0.43, 0.70);
    private static final StrokeRatio STROKE_END = new StrokeRatio(0.76, 0.32);
    private static final List<StrokeRatio> STROKE = List.of(STROKE_START, STROKE_BEND, STROKE_END);

    // 체크 꺾은선의 한 점을 원 지름에 대한 비율로 나타낸다.
    private record StrokeRatio(double x, double y) {}

    static ReadyCheckMark rightOfLabel(int labelLeft, int labelTop, int labelWidth, int labelHeight) {
        int circleLeft = labelLeft + labelWidth + GAP_FROM_LABEL;
        int circleTop = labelTop + (labelHeight - CIRCLE_DIAMETER) / 2;
        return new ReadyCheckMark(circleLeft, circleTop, CIRCLE_DIAMETER);
    }

    int[] checkStrokeXs() {
        return strokeCoordinates(circleLeft, StrokeRatio::x);
    }

    int[] checkStrokeYs() {
        return strokeCoordinates(circleTop, StrokeRatio::y);
    }

    private int[] strokeCoordinates(int origin, ToDoubleFunction<StrokeRatio> ratio) {
        return STROKE.stream()
                .mapToInt(point -> origin + (int) Math.round(circleDiameter * ratio.applyAsDouble(point)))
                .toArray();
    }
}
