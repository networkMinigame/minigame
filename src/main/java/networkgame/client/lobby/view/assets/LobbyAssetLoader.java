package networkgame.client.lobby.view.assets;

import java.io.IOException;
import networkgame.client.assets.ButtonImages;
import networkgame.client.assets.ResourceImages;

/**
 * 리소스 폴더의 파일 배치대로 로비 그림을 읽어 {@link LobbyAssets}를 만든다. 파일 이름 규칙은 여기만 안다.
 */
public final class LobbyAssetLoader {
    private static final String MAP = "map/lobby.png";

    private LobbyAssetLoader() {}

    /**
     * 지도와 아래 버튼 그림을 읽는다. EDT가 아닌 스레드에서 부른다.
     * 준비·게임 시작 버튼({@code lobby/*-wood-*}, 172×68)은
     * <a href="https://www.figma.com/design/LAU5Tj6zViumSCpRjGhBik/?node-id=239-2">피그마 로비 버튼 시안</a>에서 1배로 내보냈다.
     *
     * @throws IOException 그림 파일이 없거나 이미지로 읽을 수 없는 경우
     */
    public static LobbyAssets load() throws IOException {
        LobbyAssets assets = new LobbyAssets(
                ResourceImages.read(MAP),
                ButtonImages.load("lobby/ready-wood"),
                ButtonImages.load("lobby/start-wood"),
                ResourceImages.read("lobby/start-wood-disabled.png"));
        assets.setArena(ResourceImages.read("map/shoulder-bash-arena-grass-v4.png"));
        return assets;
    }
}
