package networkgame.client.dodge.view.assets;

import java.awt.image.BufferedImage;
import java.io.IOException;
import networkgame.client.assets.ResourceImages;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class DodgeAssetLoader {
    private static final Logger log = LoggerFactory.getLogger(DodgeAssetLoader.class);
    private static final String ARENA = "map/shoulder-bash-arena-grass-v4.png";

    private DodgeAssetLoader() {}

    public static DodgeAssets load() throws IOException {
        BufferedImage arena = readArena();
        DogSprites dogs = DogAssetLoader.load();
        log.info("경기 에셋 로딩 완료 arena={} width={} height={}", ARENA, arena.getWidth(), arena.getHeight());
        return new DodgeAssets(arena, dogs);
    }

    private static BufferedImage readArena() throws IOException {
        try {
            return ResourceImages.read(ARENA);
        } catch (IOException error) {
            log.error("경기장 에셋 로딩 실패 path={}", ARENA, error);
            throw error;
        }
    }
}
