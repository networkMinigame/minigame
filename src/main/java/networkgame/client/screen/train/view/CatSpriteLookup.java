package networkgame.client.screen.train.view;

import java.awt.image.BufferedImage;
import networkgame.protocol.Direction;

/** 참가자에게 배정된 고양이 그림 한 장을 고른다. 공용 CatAssets의 고양이 그림을 그대로 넘겨받는다. */
@FunctionalInterface
public interface CatSpriteLookup {

    /**
     * 지금 그릴 고양이 그림 한 장을 돌려준다.
     *
     * @param character 고른 고양이 번호. 0부터
     * @param tick 걷는 중일 때 1 늘 때마다 다음 걷기 그림으로 넘어간다
     */
    BufferedImage sprite(int character, Direction direction, boolean walking, long tick);
}
