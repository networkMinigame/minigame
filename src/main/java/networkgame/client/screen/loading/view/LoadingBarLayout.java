package networkgame.client.screen.loading.view;

/** 화면에 그릴 진행 바의 테두리, 빈 칸, 채움 영역. */
record LoadingBarLayout(Bounds borderBounds, Bounds trackBounds, Bounds fillBounds) {
    private static final int BACKGROUND_WIDTH = 1920;
    private static final int BACKGROUND_HEIGHT = 1080;
    private static final int BAR_X = 255;
    private static final int BAR_Y = 981;
    private static final int BAR_WIDTH = 1410;
    private static final int BAR_HEIGHT = 33;
    private static final int BORDER_THICKNESS = 2;
    private static final int FILL_INSET = 4;

    static LoadingBarLayout fitToBackground(LoadingBackgroundLayout background, double progress) {
        double scaleX = (double) background.width() / BACKGROUND_WIDTH;
        double scaleY = (double) background.height() / BACKGROUND_HEIGHT;
        Bounds borderBounds = new Bounds(
                background.x() + BAR_X * scaleX,
                background.y() + BAR_Y * scaleY,
                BAR_WIDTH * scaleX,
                BAR_HEIGHT * scaleY);
        Bounds trackBounds = borderBounds.inset(BORDER_THICKNESS * scaleX, BORDER_THICKNESS * scaleY);
        Bounds fullFill = trackBounds.inset(FILL_INSET * scaleX, FILL_INSET * scaleY);
        return new LoadingBarLayout(borderBounds, trackBounds, fullFill.withWidthFraction(progress));
    }

    record Bounds(double x, double y, double width, double height) {
        private Bounds inset(double horizontal, double vertical) {
            return new Bounds(x + horizontal, y + vertical, width - 2 * horizontal, height - 2 * vertical);
        }

        private Bounds withWidthFraction(double fraction) {
            return new Bounds(x, y, width * fraction, height);
        }
    }
}
