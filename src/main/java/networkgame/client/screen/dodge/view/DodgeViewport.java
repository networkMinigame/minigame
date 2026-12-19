package networkgame.client.screen.dodge.view;

import networkgame.game.dodge.DodgeArena;

record DodgeViewport(
        double backgroundX,
        double backgroundY,
        double backgroundWidth,
        double backgroundHeight,
        double arenaX,
        double arenaY,
        double cellSize) {
    static DodgeViewport fitToWindow(int width, int height, int imageWidth, int imageHeight) {
        if (width <= 0 || height <= 0 || imageWidth <= 0 || imageHeight <= 0) {
            throw new IllegalArgumentException("창과 배경 이미지 크기는 양수여야 합니다.");
        }
        double scale = Math.min((double) width / imageWidth, (double) height / imageHeight);
        double backgroundWidth = imageWidth * scale;
        double backgroundHeight = imageHeight * scale;
        double arenaSize = Math.min(backgroundWidth, backgroundHeight) * 0.8;
        return new DodgeViewport(
                (width - backgroundWidth) / 2,
                (height - backgroundHeight) / 2,
                backgroundWidth,
                backgroundHeight,
                (width - arenaSize) / 2,
                (height - arenaSize) / 2,
                arenaSize / DodgeArena.GRID_SIZE);
    }

    double toScreenX(double arenaX) {
        return this.arenaX + arenaX * cellSize;
    }

    double toScreenY(double arenaY) {
        return this.arenaY + arenaY * cellSize;
    }
}
