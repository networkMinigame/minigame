package networkgame.client.minigame.train.view;

final class TrainCamera {
    // 출처: resources/train/layout.json의 world·camera 폭.
    static final int WORLD_WIDTH = 1895;
    static final int VIEW_WIDTH = 1280;

    private TrainCamera() {}

    static double leftXFollowing(double footX) {
        return Math.clamp(footX - VIEW_WIDTH / 2.0, 0, WORLD_WIDTH - VIEW_WIDTH);
    }
}
