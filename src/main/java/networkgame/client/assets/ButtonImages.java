package networkgame.client.assets;

import java.awt.image.BufferedImage;
import java.io.IOException;

/** 버튼 하나의 상태별 그림. 파일 이름은 {@code <이름>-normal/-hover/-pressed.png}다. */
public record ButtonImages(BufferedImage normal, BufferedImage hover, BufferedImage pressed) {

    public static ButtonImages load(String pathPrefix) throws IOException {
        return new ButtonImages(
                ResourceImages.read(pathPrefix + "-normal.png"),
                ResourceImages.read(pathPrefix + "-hover.png"),
                ResourceImages.read(pathPrefix + "-pressed.png"));
    }
}
