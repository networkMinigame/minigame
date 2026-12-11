package networkgame.client.minigame.train.view.assets;

import java.awt.image.BufferedImage;
import java.io.IOException;
import networkgame.client.assets.ResourceImages;

public record TrainAssets(BufferedImage carriage) {

    public static TrainAssets load() throws IOException {
        return new TrainAssets(ResourceImages.read("train/carriage.png"));
    }
}
