package networkgame.client.assets;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import networkgame.protocol.Direction;

/** 로비와 경기 화면이 함께 쓰는 고양이 4마리의 서 있는 그림과 걷기 그림. */
public final class CatAssets {
    private static final int CAT_COUNT = 4;
    private static final int RUN_FRAMES = 16;

    private final List<CatSprites> catSpritesByCharacter;

    /** @param catSpritesByCharacter 고양이 번호({@code character}) 순서대로 */
    CatAssets(List<CatSprites> catSpritesByCharacter) {
        this.catSpritesByCharacter = List.copyOf(catSpritesByCharacter);
    }

    /**
     * 고양이 4마리의 모든 방향 그림을 읽는다. 그림이 수백 장이라 EDT가 아닌 스레드에서 부른다.
     *
     * @throws IOException 그림 파일이 없거나 이미지로 읽을 수 없는 경우
     */
    public static CatAssets load() throws IOException {
        List<CatSprites> cats = new ArrayList<>();
        for (int character = 0; character < CAT_COUNT; character++) {
            cats.add(loadCat(character));
        }
        return new CatAssets(cats);
    }

    /**
     * 지금 그릴 고양이 그림 한 장을 고른다.
     *
     * @param character 고양이 번호. 0 이상, 고양이 수 미만
     */
    public BufferedImage sprite(int character, Direction direction, boolean walking, long tick) {
        return catSpritesByCharacter.get(character).frame(direction, walking, tick);
    }

    public BufferedImage idleSprite(int character, Direction direction) {
        return sprite(character, direction, false, 0);
    }

    /** 고양이의 정면 기본 자세를 반환한다. */
    public BufferedImage frontFacingSprite(int character) {
        return idleSprite(character, Direction.DOWN);
    }

    private static CatSprites loadCat(int character) throws IOException {
        String base = basePath(character);
        Map<Direction, BufferedImage> idle = new EnumMap<>(Direction.class);
        Map<Direction, List<BufferedImage>> run = new EnumMap<>(Direction.class);
        for (Direction direction : Direction.values()) {
            idle.put(direction, loadIdle(base, direction));
            run.put(direction, loadRun(base, direction));
        }
        return new CatSprites(idle, run);
    }

    // 파일 폴더는 player1부터 시작해서 고양이 번호(0부터)에 1을 더한다.
    // 예: 0번 고양이 → characters/round-cats/player1/player1
    private static String basePath(int character) {
        String player = "player" + (character + 1);
        return "characters/round-cats/" + player + "/" + player;
    }

    // 예: player1_idle_left_01.png
    private static BufferedImage loadIdle(String base, Direction direction) throws IOException {
        return ResourceImages.read(base + "_idle_" + facing(direction) + "_01.png");
    }

    // 예: player1_run_left_01.png ~ player1_run_left_16.png
    private static List<BufferedImage> loadRun(String base, Direction direction) throws IOException {
        List<BufferedImage> frames = new ArrayList<>(RUN_FRAMES);
        for (int frame = 1; frame <= RUN_FRAMES; frame++) {
            frames.add(ResourceImages.read(
                    base + "_run_" + facing(direction) + "_" + String.format(Locale.ROOT, "%02d.png", frame)));
        }
        return frames;
    }

    // 파일 이름에는 방향이 소문자로 들어간다. 터키어 등 다른 언어 설정에서도 같은 글자가 나오게 Locale.ROOT를 쓴다.
    private static String facing(Direction direction) {
        return direction.name().toLowerCase(Locale.ROOT);
    }
}
