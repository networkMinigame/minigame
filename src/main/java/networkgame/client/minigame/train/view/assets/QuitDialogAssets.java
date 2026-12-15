package networkgame.client.minigame.train.view.assets;

import java.awt.image.BufferedImage;
import java.io.IOException;
import networkgame.client.assets.ButtonImages;
import networkgame.client.assets.ResourceImages;

/** 종료 버튼과 종료 확인 대화상자 그림. 출처는 docs/train-assets.md. */
public record QuitDialogAssets(ButtonImages quit, ButtonImages cancel, BufferedImage panel) {

    public static QuitDialogAssets load() throws IOException {
        return new QuitDialogAssets(
                ButtonImages.load("train/quit-wood"),
                ButtonImages.load("train/cancel-wood"),
                ResourceImages.read("train/quit-dialog-panel.png"));
    }
}
