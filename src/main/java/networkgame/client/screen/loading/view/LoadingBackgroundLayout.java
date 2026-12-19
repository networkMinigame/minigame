package networkgame.client.screen.loading.view;

/** 로딩 배경을 비율을 유지한 채 창 가운데 놓을 때의 위치와 크기. */
record LoadingBackgroundLayout(int x, int y, int width, int height) {
    static LoadingBackgroundLayout fitToWindow(int windowWidth, int windowHeight, int imageWidth, int imageHeight) {
        if (!isPositiveSize(windowWidth, windowHeight) || !isPositiveSize(imageWidth, imageHeight)) {
            throw new IllegalArgumentException("창과 배경 이미지 크기는 양수여야 합니다.");
        }
        double widthScale = (double) windowWidth / imageWidth;
        double heightScale = (double) windowHeight / imageHeight;
        double scale = Math.min(widthScale, heightScale);
        int width = (int) Math.round(imageWidth * scale);
        int height = (int) Math.round(imageHeight * scale);
        int x = (windowWidth - width) / 2;
        int y = (windowHeight - height) / 2;
        return new LoadingBackgroundLayout(x, y, width, height);
    }

    private static boolean isPositiveSize(int width, int height) {
        return width > 0 && height > 0;
    }
}
