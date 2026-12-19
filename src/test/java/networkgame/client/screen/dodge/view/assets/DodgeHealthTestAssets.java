package networkgame.client.screen.dodge.view.assets;

import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;

/** 강아지 상태를 그리지 않는 피격 동기화 테스트의 단색 에셋이다. */
public final class DodgeHealthTestAssets {
    private DodgeHealthTestAssets() {}

    public static DodgeAssets withoutDogSprites(BufferedImage arena, BufferedImage stunned) {
        return new DodgeAssets(arena, new DogSprites(Map.of(), Map.of()), List.of(stunned, stunned), stunned);
    }
}
