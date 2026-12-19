package networkgame.client.screen.dodge.view.assets;

import java.awt.image.BufferedImage;
import java.util.List;

public record DodgeAssets(
        BufferedImage arenaImage,
        DogSprites dogSprites,
        List<BufferedImage> stunnedCatImages,
        BufferedImage eliminatedCatImage) {
    public DodgeAssets {
        stunnedCatImages = List.copyOf(stunnedCatImages);
    }
}
