package networkgame.game.train.carriage;

import java.awt.geom.Rectangle2D;

/**
 * 깊이 y가 클수록 앞쪽이라 승객을 크게 그린다. 바닥 승객은 깊이 y가 발 y와 같다.
 * 서버의 승객 겹침 검사와 클라이언트의 승객 그리기가 같은 크기를 쓰도록 둘이 함께 쓴다.
 */
public final class TrainPerspective {
    // 출처: resources/train/layout.json의 passengers. 시안의 승객 크기는 발 y에 대해 이 두 점을 잇는 직선 위에 있다.
    static final double BACK_FOOT_Y = 568;
    static final double BACK_SIZE = 112;
    static final double FRONT_FOOT_Y = 684;
    static final double FRONT_SIZE = 140;

    private TrainPerspective() {}

    public static double passengerSizeAt(double depthY) {
        double sizePerFootY = (FRONT_SIZE - BACK_SIZE) / (FRONT_FOOT_Y - BACK_FOOT_Y);
        return BACK_SIZE + (depthY - BACK_FOOT_Y) * sizePerFootY;
    }

    // 크기는 깊이 y로 정하고, 위치는 발밑 가운데가 발 좌표에 오도록 둔다.
    public static Rectangle2D passengerBounds(TrainCarriage.FootPosition foot, double depthY) {
        double size = passengerSizeAt(depthY);
        double spriteLeft = foot.x() - size / 2;
        double spriteTop = foot.y() - size;
        return new Rectangle2D.Double(spriteLeft, spriteTop, size, size);
    }

    /** 두 그림이 겹친 넓이를 작은 쪽 그림 넓이로 나눈 값. 0은 안 겹침, 1은 작은 쪽이 다 가려짐이다. */
    public static double overlapRatio(Rectangle2D first, Rectangle2D second) {
        double smallerArea = Math.min(area(first), area(second));
        Rectangle2D overlap = first.createIntersection(second);
        double overlapArea = overlap.isEmpty() ? 0 : area(overlap);
        return overlapArea / smallerArea;
    }

    private static double area(Rectangle2D bounds) {
        return bounds.getWidth() * bounds.getHeight();
    }
}
