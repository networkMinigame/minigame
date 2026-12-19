package networkgame.client.screen.lobby.view;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** 배경과 플레이어에 같은 지도 좌표계를 적용한다. */
record LobbyViewport(double left, double top, double scale, int mapWidth, int mapHeight) {
    static LobbyViewport fitToWindow(int panelWidth, int panelHeight, BufferedImage map) {
        int mapWidth = map.getWidth();
        int mapHeight = map.getHeight();
        double scale = scaleToFitPanel(panelWidth, panelHeight, mapWidth, mapHeight);
        double left = (panelWidth - mapWidth * scale) / 2;
        double top = (panelHeight - mapHeight * scale) / 2;
        return new LobbyViewport(left, top, scale, mapWidth, mapHeight);
    }

    private static double scaleToFitPanel(int panelWidth, int panelHeight, int mapWidth, int mapHeight) {
        double widthScale = (double) panelWidth / mapWidth;
        double heightScale = (double) panelHeight / mapHeight;
        return Math.min(widthScale, heightScale);
    }

    void applyTo(Graphics2D canvas) {
        canvas.translate(left, top);
        canvas.scale(scale, scale);
        canvas.clipRect(0, 0, mapWidth, mapHeight);
    }
}
