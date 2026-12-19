package networkgame.client.screen.lobby.view;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** 배경과 플레이어에 같은 지도 좌표계를 적용한다. */
record LobbyViewport(double left, double top, double scale, int mapWidth, int mapHeight) {
    static LobbyViewport fitToWindow(int panelWidth, int panelHeight, BufferedImage map) {
        int mapWidth = map.getWidth();
        int mapHeight = map.getHeight();
        double widthScale = (double) panelWidth / mapWidth;
        double heightScale = (double) panelHeight / mapHeight;
        double scale = Math.min(widthScale, heightScale);
        double left = (panelWidth - mapWidth * scale) / 2;
        double top = (panelHeight - mapHeight * scale) / 2;
        return new LobbyViewport(left, top, scale, mapWidth, mapHeight);
    }

    void applyTo(Graphics2D canvas) {
        canvas.translate(left, top);
        canvas.scale(scale, scale);
        canvas.clipRect(0, 0, mapWidth, mapHeight);
    }
}
