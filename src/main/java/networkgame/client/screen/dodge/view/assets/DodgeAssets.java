package networkgame.client.screen.dodge.view.assets;

import java.awt.image.BufferedImage;
import java.util.List;

public record DodgeAssets(
        BufferedImage arena, DogSprites dogs, List<BufferedImage> stunnedCats, BufferedImage eliminatedCat) {
    public DodgeAssets {
        stunnedCats = List.copyOf(stunnedCats);
    }
}
