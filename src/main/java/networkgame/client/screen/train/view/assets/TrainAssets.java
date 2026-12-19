package networkgame.client.screen.train.view.assets;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import networkgame.client.assets.ResourceImages;
import networkgame.game.train.carriage.TrainCarriage;
import networkgame.protocol.Direction;

/** 열차 화면 그림. 한 번 읽어서 여러 플레이어 칸에서 같이 쓴다. */
public record TrainAssets(
        BufferedImage carriageImage,
        BufferedImage counterUpImage,
        BufferedImage counterDownImage,
        List<Map<Direction, BufferedImage>> passengerIdleByAppearance) {

    // 참가자 고양이 그림은 공용 CatAssets의 것을 쓴다. 승객도 player1부터 쓰며, 참가자에게 배정된 고양이와 같은 그림일 수 있다.
    private static final int FIRST_PASSENGER_CAT = 1;

    public static TrainAssets load() throws IOException {
        BufferedImage carriageImage = ResourceImages.read("train/carriage.png");
        BufferedImage counterUpImage = ResourceImages.read("train/counter-up.png");
        BufferedImage counterDownImage = ResourceImages.read("train/counter-down.png");
        List<Map<Direction, BufferedImage>> passengerIdleByAppearance = loadPassengerIdles();
        return new TrainAssets(carriageImage, counterUpImage, counterDownImage, passengerIdleByAppearance);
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
}
