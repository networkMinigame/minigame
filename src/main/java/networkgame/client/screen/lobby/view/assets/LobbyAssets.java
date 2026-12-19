package networkgame.client.screen.lobby.view.assets;

import java.awt.image.BufferedImage;
import networkgame.client.assets.ButtonImages;

/**
 * 로비에서 쓰는 지도와 아래 버튼 그림. 파일은 읽지 않는다. 만드는 일은 {@link LobbyAssetLoader}가 맡는다.
 */
public final class LobbyAssets {
    private final BufferedImage mapImage;
    private final ButtonImages readyButtonImages;
    private final ButtonImages startButtonImages;
    private final BufferedImage disabledStartButtonImage;

    LobbyAssets(
            BufferedImage mapImage,
            ButtonImages readyButtonImages,
            ButtonImages startButtonImages,
            BufferedImage disabledStartButtonImage) {
        this.mapImage = mapImage;
        this.readyButtonImages = readyButtonImages;
        this.startButtonImages = startButtonImages;
        this.disabledStartButtonImage = disabledStartButtonImage;
    }

    /** 참가자 화면의 준비 버튼. 준비한 동안은 눌린 그림을 계속 쓴다. */
    public ButtonImages readyButton() {
        return readyButtonImages;
    }

    /** 방장 화면의 게임 시작 버튼. */
    public ButtonImages startButton() {
        return startButtonImages;
    }

    /** 아직 시작할 수 없을 때의 게임 시작 버튼. */
    public BufferedImage startButtonDisabled() {
        return disabledStartButtonImage;
    }

    /** 로비 지도. 이 그림의 픽셀 좌표가 플레이어 좌표({@code x}, {@code y})의 기준이다. */
    public BufferedImage map() {
        return mapImage;
    }
}
