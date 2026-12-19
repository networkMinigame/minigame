package networkgame.client.screen.lobby.view.assets;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LobbyAssetLoaderTest {
    @Test
    @DisplayName("리소스에서 로비 지도를 읽는다")
    void loadsMap() throws IOException {
        // when
        LobbyAssets assets = LobbyAssetLoader.load();

        // then
        assertThat(assets.map()).isNotNull();
    }
}
