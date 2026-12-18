package networkgame.client.minigame.train.view;

import java.awt.geom.Rectangle2D;
import java.util.Comparator;
import java.util.List;
import networkgame.game.train.Passenger;

/** 깊이 y가 클수록 앞쪽이라 승객을 크게 그린다. 복도 승객은 깊이 y가 발 y와 같다. */
final class TrainPerspective {
    // 출처: resources/train/layout.json의 passengers. 시안의 승객 크기는 발 y에 대해 이 두 점을 잇는 직선 위에 있다.
    static final double BACK_FOOT_Y = 568;
    static final double BACK_SIZE = 112;
    static final double FRONT_FOOT_Y = 684;
    static final double FRONT_SIZE = 140;

    private TrainPerspective() {}

    static double passengerSizeAt(double depthY) {
        double sizePerFootY = (FRONT_SIZE - BACK_SIZE) / (FRONT_FOOT_Y - BACK_FOOT_Y);
        return BACK_SIZE + (depthY - BACK_FOOT_Y) * sizePerFootY;
    }

    // 안쪽 승객을 먼저 그려야 앞 승객에게 가려진다.
    static List<Passenger> backToFront(List<Passenger> passengers) {
        return passengers.stream()
                .sorted(Comparator.comparingDouble(Passenger::depthY))
                .toList();
    }

    // 크기는 깊이 y로 정하고, 위치는 발밑 가운데가 발 좌표에 오도록 둔다.
    static Rectangle2D passengerBounds(Passenger passenger) {
        double size = passengerSizeAt(passenger.depthY());
        double spriteLeft = passenger.foot().x() - size / 2;
        double spriteTop = passenger.foot().y() - size;
        return new Rectangle2D.Double(spriteLeft, spriteTop, size, size);
    }
}
