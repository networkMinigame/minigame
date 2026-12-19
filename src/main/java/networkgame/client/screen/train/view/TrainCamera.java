package networkgame.client.screen.train.view;

final class TrainCamera {
    // 출처: resources/train/layout.json의 world·camera 크기.
    static final int WORLD_WIDTH = 1895;
    static final int VIEW_WIDTH = 1280;
    static final int VIEW_HEIGHT = 720;

    private TrainCamera() {}

    static double leftXFollowing(double footX) {
        return Math.clamp(footX - VIEW_WIDTH / 2.0, 0, WORLD_WIDTH - VIEW_WIDTH);
    }
}
