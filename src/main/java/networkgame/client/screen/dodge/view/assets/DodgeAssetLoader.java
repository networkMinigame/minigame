package networkgame.client.screen.dodge.view.assets;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import networkgame.client.assets.ResourceImages;
import networkgame.protocol.Direction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class DodgeAssetLoader {
    private static final Logger log = LoggerFactory.getLogger(DodgeAssetLoader.class);
    private static final String ARENA = "map/shoulder-bash-arena-grass-v4.png";
    private static final String ELIMINATED_CAT = "characters/round-cats/player1/player1_stun_01_gray_50.png";
    private static final String DOG_DIRECTORY = "enemies/helmet-dog";
    private static final Set<Direction> SUPPORTED_DIRECTIONS =
            EnumSet.of(Direction.DOWN, Direction.LEFT, Direction.RIGHT);
    private static final int CAT_COUNT = 4;
    private static final int RUN_FRAMES = 3;

    private DodgeAssetLoader() {}

    public static DodgeAssets load() throws IOException {
        BufferedImage arena = read(ARENA);
        DogSprites dogs = loadDogs(DOG_DIRECTORY);
        List<BufferedImage> stunnedCats = loadStunnedCats();
        BufferedImage eliminatedCat = read(ELIMINATED_CAT);
        log.info("경기 에셋 준비 완료 arenaWidth={} arenaHeight={}", arena.getWidth(), arena.getHeight());
        return new DodgeAssets(arena, dogs, stunnedCats, eliminatedCat);
    }

    private static List<BufferedImage> loadStunnedCats() throws IOException {
        List<BufferedImage> cats = new ArrayList<>();
        for (int number = 1; number <= CAT_COUNT; number++) {
            String player = "player" + number;
            cats.add(read("characters/round-cats/" + player + "/" + player + "_stun_01.png"));
        }
        return cats;
    }

    static DogSprites loadDogs(String directory) throws IOException {
        Map<Direction, BufferedImage> ready = new EnumMap<>(Direction.class);
        Map<Direction, List<BufferedImage>> run = new EnumMap<>(Direction.class);
        for (Direction direction : SUPPORTED_DIRECTIONS) {
            String facing = direction.name().toLowerCase(Locale.ROOT);
            ready.put(direction, read(directory + "/dog_ready_" + facing + "_01.png"));
            List<BufferedImage> frames = new ArrayList<>();
            for (int frame = 1; frame <= RUN_FRAMES; frame++) {
                frames.add(read(
                        directory + "/dog_run_" + facing + "_" + String.format(Locale.ROOT, "%02d", frame) + ".png"));
            }
            run.put(direction, List.copyOf(frames));
        }
        log.info(
                "강아지 에셋 로딩 완료 directory={} directions={} readyFrames={} runFramesPerDirection={}",
                directory,
                SUPPORTED_DIRECTIONS,
                ready.size(),
                RUN_FRAMES);
        return new DogSprites(ready, run);
    }

    private static BufferedImage read(String path) throws IOException {
        try {
            return ResourceImages.read(path);
        } catch (IOException error) {
            log.error("경기 에셋 로딩 실패 path={}", path, error);
            throw error;
        }
    }
}
