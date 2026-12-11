package networkgame.client.minigame.train.view.assets;

import java.awt.image.BufferedImage;
import java.io.IOException;
import networkgame.client.assets.ResourceImages;

/** 열차 화면 그림. 한 번 읽어서 여러 플레이어 칸에서 같이 쓴다. */
public record TrainAssets(BufferedImage carriage, BufferedImage player, BufferedImage bag) {

    // 1P는 로비와 같은 player1 고양이, 가방은 layout.json의 bagsBySeat 첫 번째(빨강)다.
    public static TrainAssets load() throws IOException {
        return new TrainAssets(
                ResourceImages.read("train/carriage.png"),
                ResourceImages.read("characters/round-cats/player1/player1_idle_right_01.png"),
                ResourceImages.read("train/pack-red.png"));
    }
}
