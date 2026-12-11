package networkgame.client.dodge.view.assets;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import networkgame.client.assets.ResourceImages;
import networkgame.protocol.Direction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class DogAssetLoader {
    private static final Logger log = LoggerFactory.getLogger(DogAssetLoader.class);
    private static final List<Direction> DIRECTIONS = List.of(Direction.DOWN, Direction.LEFT, Direction.RIGHT);
    private static final int RUN_FRAMES = 3;

    private DogAssetLoader() {}

    public static DogSprites load() throws IOException {
        return load("enemies/helmet-dog");
    }

    static DogSprites load(String directory) throws IOException {
        Map<Direction, BufferedImage> ready = new EnumMap<>(Direction.class);
        Map<Direction, List<BufferedImage>> run = new EnumMap<>(Direction.class);
        for (Direction direction : DIRECTIONS) {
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
                DIRECTIONS,
                ready.size(),
                RUN_FRAMES);
        return new DogSprites(ready, run);
    }

    private static BufferedImage read(String path) throws IOException {
        try {
            return ResourceImages.read(path);
        } catch (IOException error) {
            log.error("강아지 에셋 로딩 실패 path={}", path, error);
            throw error;
        }
    }
}
