package networkgame.client.screen.dodge.view.assets;

import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;
import networkgame.protocol.Direction;

public final class DogSprites {
    private final Map<Direction, BufferedImage> readySpritesByDirection;
    private final Map<Direction, List<BufferedImage>> runFramesByDirection;

    DogSprites(
            Map<Direction, BufferedImage> readySpritesByDirection,
            Map<Direction, List<BufferedImage>> runFramesByDirection) {
        this.readySpritesByDirection = Map.copyOf(readySpritesByDirection);
        this.runFramesByDirection = Map.copyOf(runFramesByDirection);
    }

    public boolean supports(Direction direction) {
        return readySpritesByDirection.containsKey(direction);
    }

    public BufferedImage ready(Direction direction) {
        requireSupportedDirection(direction);
        return readySpritesByDirection.get(direction);
    }

    public BufferedImage runFrame(Direction direction, long tick) {
        requireSupportedDirection(direction);
        List<BufferedImage> frames = runFramesByDirection.get(direction);
        return frames.get(Math.floorMod(tick, frames.size()));
    }

    private void requireSupportedDirection(Direction direction) {
        if (!supports(direction)) {
            throw new IllegalArgumentException("강아지 에셋이 없는 방향입니다. " + direction);
        }
    }
}
