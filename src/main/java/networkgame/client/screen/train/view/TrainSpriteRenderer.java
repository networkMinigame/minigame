package networkgame.client.screen.train.view;

import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;

final class TrainSpriteRenderer {

    private TrainSpriteRenderer() {}

    // drawImage(int, int)는 좌표를 정수로 잘라 걸을 때 흔들려서, 실수 위치를 변환 행렬로 넘긴다.
    static void drawAt(Graphics2D cell, BufferedImage image, double left, double top, double size) {
        AffineTransform transform = AffineTransform.getTranslateInstance(left, top);
        transform.scale(size / image.getWidth(), size / image.getHeight());
        cell.drawImage(image, transform, null);
    }
}
