package networkgame.client.minigame.train.view.assets;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import networkgame.client.assets.ResourceImages;
import networkgame.game.train.TrainCarriage;
import networkgame.protocol.Direction;

/** 열차 화면 그림. 한 번 읽어서 여러 플레이어 칸에서 같이 쓴다. */
public record TrainAssets(
        BufferedImage carriage,
        BufferedImage playerIdleRight,
        BufferedImage playerIdleLeft,
        List<BufferedImage> playerRunRight,
        List<BufferedImage> playerRunLeft,
        BufferedImage bag,
        List<Map<Direction, BufferedImage>> passengerIdleByAppearance) {

    private static final String FIRST_PLAYER_BASE = "characters/round-cats/player1/player1";
    private static final int RUN_FRAMES = 16;
    // 승객은 1P 고양이(player1)와 헷갈리지 않게 player2부터 쓴다.
    private static final int FIRST_PASSENGER_CAT = 2;

    // 1P는 로비와 같은 player1 고양이, 가방은 layout.json의 bagsBySeat 첫 번째(빨강)다.
    public static TrainAssets load() throws IOException {
        BufferedImage carriage = ResourceImages.read("train/carriage.png");
        BufferedImage playerIdleRight = ResourceImages.read(FIRST_PLAYER_BASE + "_idle_right_01.png");
        BufferedImage playerIdleLeft = ResourceImages.read(FIRST_PLAYER_BASE + "_idle_left_01.png");
        List<BufferedImage> playerRunRight = loadRun("right");
        List<BufferedImage> playerRunLeft = loadRun("left");
        BufferedImage bag = ResourceImages.read("train/pack-red.png");
        List<Map<Direction, BufferedImage>> passengerIdleByAppearance = loadPassengerIdles();
        return new TrainAssets(
                carriage,
                playerIdleRight,
                playerIdleLeft,
                playerRunRight,
                playerRunLeft,
                bag,
                passengerIdleByAppearance);
    }

    public BufferedImage passengerIdle(int appearance, Direction facingDirection) {
        Map<Direction, BufferedImage> idleByDirection = passengerIdleByAppearance.get(appearance);
        return idleByDirection.get(facingDirection);
    }

    private static List<Map<Direction, BufferedImage>> loadPassengerIdles() throws IOException {
        List<Map<Direction, BufferedImage>> idleByAppearance =
                new ArrayList<>(TrainCarriage.PASSENGER_APPEARANCE_COUNT);
        for (int appearance = 0; appearance < TrainCarriage.PASSENGER_APPEARANCE_COUNT; appearance++) {
            idleByAppearance.add(loadIdleOfCat(FIRST_PASSENGER_CAT + appearance));
        }
        return List.copyOf(idleByAppearance);
    }

    private static Map<Direction, BufferedImage> loadIdleOfCat(int cat) throws IOException {
        String catBase = "characters/round-cats/player" + cat + "/player" + cat;
        Map<Direction, BufferedImage> idleByDirection = new EnumMap<>(Direction.class);
        for (Direction direction : Direction.values()) {
            String idlePath = catBase + "_idle_" + direction.name().toLowerCase(Locale.ROOT) + "_01.png";
            idleByDirection.put(direction, ResourceImages.read(idlePath));
        }
        return idleByDirection;
    }

    private static List<BufferedImage> loadRun(String facing) throws IOException {
        List<BufferedImage> frames = new ArrayList<>(RUN_FRAMES);
        for (int frame = 1; frame <= RUN_FRAMES; frame++) {
            String runFramePath =
                    FIRST_PLAYER_BASE + "_run_" + facing + "_" + String.format(Locale.ROOT, "%02d.png", frame);
            frames.add(ResourceImages.read(runFramePath));
        }
        return List.copyOf(frames);
    }
}
