package networkgame.client.screen.dodge.view;

import java.awt.Rectangle;
import java.util.List;
import networkgame.client.screen.dodge.model.DodgePlayer;
import networkgame.game.dodge.DodgeArena;

/** 한 프레임에서 목숨 표시와 캐릭터 이름표가 공유하는 패널 배치다. */
record DodgeLivesPanel(DodgePlayer dodgePlayer, Rectangle bounds, int diameter) {
    private static final int MIN_CIRCLE_DIAMETER = 8;
    private static final int MAX_CIRCLE_DIAMETER = 24;
    private static final int WINDOW_DIVISOR = 40;
    private static final int PANEL_WIDTH_IN_DIAMETERS = 12;

    /** 참가자 목록의 순서와 관계없이 서버가 배정한 캐릭터 번호로 모서리를 결정한다. */
    static List<DodgeLivesPanel> layout(List<DodgePlayer> players, int width, int height) {
        int diameter = circleDiameterFor(width, height);
        int margin = diameter / 2;
        int panelWidth = Math.min(width / 2 - 2 * margin, diameter * PANEL_WIDTH_IN_DIAMETERS);
        int panelHeight = diameter * 2;
        if (panelWidth <= 0 || height < 2 * (panelHeight + margin)) return List.of();

        Rectangle topLeft = new Rectangle(margin, margin, panelWidth, panelHeight);
        return players.stream()
                .map(player ->
                        new DodgeLivesPanel(player, cornerBounds(player.character(), topLeft, width, height), diameter))
                .filter(DodgeLivesPanel::hasRoomForName)
                .toList();
    }

    private static int circleDiameterFor(int width, int height) {
        return Math.clamp(Math.min(width, height) / WINDOW_DIVISOR, MIN_CIRCLE_DIAMETER, MAX_CIRCLE_DIAMETER);
    }

    private static Rectangle cornerBounds(int character, Rectangle topLeft, int width, int height) {
        int right = width - topLeft.x - topLeft.width;
        int bottom = height - topLeft.y - topLeft.height;
        return switch (character) {
            case 0 -> new Rectangle(topLeft);
            case 1 -> new Rectangle(right, topLeft.y, topLeft.width, topLeft.height);
            case 2 -> new Rectangle(topLeft.x, bottom, topLeft.width, topLeft.height);
            case 3 -> new Rectangle(right, bottom, topLeft.width, topLeft.height);
            default -> throw new IllegalArgumentException("지원하지 않는 캐릭터 번호: " + character);
        };
    }

    private boolean hasRoomForName() {
        return nameWidth() > 0;
    }

    int padding() {
        return diameter / 2;
    }

    int nameWidth() {
        return circleX(0) - bounds.x - 2 * padding();
    }

    int circleX(int index) {
        int gap = diameter / 3;
        int lastCircleX = bounds.x + bounds.width - padding() - diameter;
        int circlesAfter = DodgeArena.INITIAL_LIVES - 1 - index;
        return lastCircleX - circlesAfter * (diameter + gap);
    }
}
