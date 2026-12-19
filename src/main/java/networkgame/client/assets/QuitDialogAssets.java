package networkgame.client.assets;

import java.awt.image.BufferedImage;
import java.io.IOException;

/** 종료 버튼과 종료 확인 대화상자 그림. 출처는 docs/train-assets.md. */
public record QuitDialogAssets(
        ButtonImages quitButtonImages, ButtonImages cancelButtonImages, BufferedImage panelImage) {

    public static QuitDialogAssets load() throws IOException {
        return new QuitDialogAssets(
                ButtonImages.load("train/quit-wood"),
                ButtonImages.load("train/cancel-wood"),
                ResourceImages.read("train/quit-dialog-panel.png"));
    }
}
