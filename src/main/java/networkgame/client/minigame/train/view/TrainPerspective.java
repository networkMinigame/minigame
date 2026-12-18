package networkgame.client.minigame.train.view;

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
}
