package networkgame.client.screen.dodge.view.assets;

import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;
import networkgame.protocol.Direction;

public final class DogSprites {
    private final Map<Direction, BufferedImage> ready;
    private final Map<Direction, List<BufferedImage>> run;

    DogSprites(Map<Direction, BufferedImage> ready, Map<Direction, List<BufferedImage>> run) {
        this.ready = Map.copyOf(ready);
        this.run = Map.copyOf(run);
    }

    public boolean supports(Direction direction) {
        return ready.containsKey(direction);
    }

    public BufferedImage ready(Direction direction) {
        requireSupportedDirection(direction);
        return ready.get(direction);
    }

    public BufferedImage runFrame(Direction direction, long tick) {
        requireSupportedDirection(direction);
        List<BufferedImage> frames = run.get(direction);
        return frames.get(Math.floorMod(tick, frames.size()));
    }

    private void requireSupportedDirection(Direction direction) {
        if (!supports(direction)) {
            throw new IllegalArgumentException("강아지 에셋이 없는 방향입니다. " + direction);
        }
    }
}
