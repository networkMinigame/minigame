package networkgame.client.screen.train.view;

import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;
import networkgame.client.screen.train.view.assets.TrainAssets;
import networkgame.game.train.carriage.TrainCarriage;
import networkgame.game.train.carriage.TrainPerspective;
import networkgame.protocol.PassengerState;

/** 한 참가자의 객차와 고정 승객을 관리한다. 카메라가 멈추면 같은 위치의 배경을 재사용한다. */
final class CarriageLayer {

    private final TrainAssets trainAssets;
    private List<PassengerState> passengers = List.of();
    private List<PassengerSprite> sprites = List.of();
    private double previousCameraX = Double.NaN;
    private AffineTransform previousTransform;
    private CachedBackground cachedBackground;

    CarriageLayer(TrainAssets trainAssets) {
        this.trainAssets = trainAssets;
    }

    void updatePassengerLayoutIfChanged(List<PassengerState> nextPassengers) {
        if (passengers.equals(nextPassengers)) return;

        passengers = List.copyOf(nextPassengers);
        sprites = preparePassengerSprites(passengers);
        cachedBackground = null;
    }

    void prepareBackgroundCache(Graphics2D cell, double cameraX) {
        AffineTransform transform = cell.getTransform();
        if (!canCacheBackground(cameraX, transform)) {
            resetCache(cameraX, transform);
            return;
        }
        if (cachedBackground == null) {
            cachedBackground = createCachedBackground(cell, cameraX, transform);
        }
    }

    void drawBackground(Graphics2D cell, Graphics2D scene) {
        if (cachedBackground == null) {
            drawCarriageAndPassengers(scene);
            return;
        }
        cachedBackground.drawOn(cell);
    }

    private boolean canCacheBackground(double cameraX, AffineTransform transform) {
        return cameraX == previousCameraX && transform.equals(previousTransform) && canReusePixels(transform);
    }

    private void resetCache(double cameraX, AffineTransform transform) {
        previousCameraX = cameraX;
        previousTransform = transform;
        cachedBackground = null;
    }

    private CachedBackground createCachedBackground(Graphics2D cell, double cameraX, AffineTransform transform) {
        double scaleX = transform.getScaleX();
        double scaleY = transform.getScaleY();
        BufferedImage image = renderBackground(cell, cameraX, scaleX, scaleY);
        return new CachedBackground(image, AffineTransform.getScaleInstance(1 / scaleX, 1 / scaleY));
    }

    private static boolean canReusePixels(AffineTransform transform) {
        // 칸의 시작점이 픽셀 사이면 원래 변환으로 그려 승객과 참가자의 위치를 맞춘다.
        return transform.getTranslateX() % 1 == 0
                && transform.getTranslateY() % 1 == 0
                && transform.getShearX() == 0
                && transform.getShearY() == 0
                && transform.getScaleX() > 0
                && transform.getScaleY() > 0;
    }

    private BufferedImage renderBackground(Graphics2D cell, double cameraX, double scaleX, double scaleY) {
        BufferedImage result = new BufferedImage(
                (int) Math.ceil(TrainCamera.VIEW_WIDTH * scaleX),
                (int) Math.ceil(TrainCamera.VIEW_HEIGHT * scaleY),
                BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D base = result.createGraphics();
        try {
            base.setRenderingHints(cell.getRenderingHints());
            base.scale(scaleX, scaleY);
            base.translate(-cameraX, 0);
            drawCarriageAndPassengers(base);
        } finally {
            base.dispose();
        }
        return result;
    }

    private void drawCarriageAndPassengers(Graphics2D scene) {
        scene.drawImage(trainAssets.carriage(), 0, 0, null);
        for (PassengerSprite sprite : sprites) sprite.draw(scene);
    }

    private List<PassengerSprite> preparePassengerSprites(List<PassengerState> passengers) {
        return PassengerDrawOrder.backToFront(passengers).stream()
                .map(this::preparePassengerSprite)
                .toList();
    }

    private PassengerSprite preparePassengerSprite(PassengerState passenger) {
        BufferedImage sprite = trainAssets.passengerIdle(passenger.appearance(), passenger.facingDirection());
        return new PassengerSprite(sprite, boundsOf(passenger));
    }

    private static Rectangle2D boundsOf(PassengerState passenger) {
        TrainCarriage.FootPosition foot = new TrainCarriage.FootPosition(passenger.footX(), passenger.footY());
        return TrainPerspective.passengerBounds(foot, passenger.depthY());
    }

    private record PassengerSprite(BufferedImage image, Rectangle2D bounds) {
        void draw(Graphics2D scene) {
            TrainSpriteRenderer.drawAt(scene, image, bounds.getX(), bounds.getY(), bounds.getWidth());
        }
    }

    private record CachedBackground(BufferedImage image, AffineTransform pixelsToCell) {
        void drawOn(Graphics2D cell) {
            cell.drawImage(image, pixelsToCell, null);
        }
    }
}
