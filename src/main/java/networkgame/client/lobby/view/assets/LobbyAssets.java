package networkgame.client.lobby.view.assets;

import java.awt.image.BufferedImage;
import java.util.List;
import networkgame.client.assets.ButtonImages;
import networkgame.protocol.Direction;

/**
 * 로비에서 쓰는 지도, 고양이, 아래 버튼 그림. 파일은 읽지 않는다. 만드는 일은 {@link LobbyAssetLoader}가 맡는다.
 */
public final class LobbyAssets {
    private final BufferedImage map;
    private BufferedImage arena;
    private final List<CatSprites> cats;
    private final ButtonImages readyButton;
    private final ButtonImages startButton;
    private final BufferedImage startButtonDisabled;

    /** @param cats 고양이 번호({@code character}) 순서대로 */
    LobbyAssets(
            BufferedImage map,
            List<CatSprites> cats,
            ButtonImages readyButton,
            ButtonImages startButton,
            BufferedImage startButtonDisabled) {
        this.map = map;
        this.cats = List.copyOf(cats);
        this.readyButton = readyButton;
        this.startButton = startButton;
        this.startButtonDisabled = startButtonDisabled;
    }

    /** 참가자 화면의 준비 버튼. 준비한 동안은 눌린 그림을 계속 쓴다. */
    public ButtonImages readyButton() {
        return readyButton;
    }

    /** 방장 화면의 게임 시작 버튼. */
    public ButtonImages startButton() {
        return startButton;
    }

    /** 아직 시작할 수 없을 때의 게임 시작 버튼. */
    public BufferedImage startButtonDisabled() {
        return startButtonDisabled;
    }

    /** 로딩 단계에서 경기장 이미지를 설정한다. EDT에 전달하기 전에 호출한다. */
    void setArena(BufferedImage arena) {
        this.arena = arena;
    }

    /** 어깨빵 경기장 이미지. */
    public BufferedImage arena() {
        return arena;
    }

    /** 로비 지도. 이 그림의 픽셀 좌표가 플레이어 좌표({@code x}, {@code y})의 기준이다. */
    public BufferedImage map() {
        return map;
    }

    /**
     * 지금 그릴 고양이 그림 한 장을 고른다.
     *
     * @param character 고양이 번호. 0 이상, 고양이 수 미만
     */
    public BufferedImage sprite(int character, Direction direction, boolean walking, long tick) {
        return cats.get(character).frame(direction, walking, tick);
    }
}
