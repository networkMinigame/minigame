package networkgame.client.screen.train.view;

import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import networkgame.client.screen.train.model.TrainPlayer;
import networkgame.protocol.Direction;

final class TrainPlayerRenderer {
    // 출처: resources/train/layout.json의 player. 객차 픽셀 기준이다.
    private static final int SPRITE_SIZE = 147;
    // 출처: layout.json의 player.footCircle. 서 있는 그림의 발은 가운데보다 보는 방향 쪽으로 치우쳐 있고
    // 발바닥이 그림 바닥보다 위에 있어서, 원 중심을 그만큼 옮겨 발이 원 안에 오게 한다.
    private static final double FOOT_CIRCLE_WIDTH = 90;
    private static final double FOOT_CIRCLE_HEIGHT = 26;
    private static final double FOOT_CIRCLE_CENTER_OFFSET_X = 16.5;
    private static final double FOOT_CIRCLE_CENTER_RISE = 14;
    private static final Color FOOT_CIRCLE_LINE = new Color(0xD6, 0x34, 0x34);
    private static final Color FOOT_CIRCLE_FILL = new Color(0xD6, 0x34, 0x34, 90);
    private static final BasicStroke FOOT_CIRCLE_STROKE = new BasicStroke(4);
    // 로비와 같은 빠르기다. 로비는 16ms 프레임 3번마다 걷기 그림을 넘긴다.
    private static final long RUN_FRAME_NANOS = 48_000_000;

    private final CatSpriteLookup catSpriteLookup;

    TrainPlayerRenderer(CatSpriteLookup catSpriteLookup) {
        this.catSpriteLookup = catSpriteLookup;
    }

    // 위치는 발밑 가운데라 그림 왼쪽 위는 (발X - 반 폭, 발Y - 높이)다.
    void draw(Graphics2D cell, TrainPlayer player, boolean localPlayer) {
        double spriteLeft = player.x() - SPRITE_SIZE / 2.0;
        double spriteTop = player.y() - SPRITE_SIZE;
        boolean facingLeft = player.direction() == Direction.LEFT;
        if (localPlayer) {
            drawFootCircle(cell, player, facingLeft);
        }
        Direction facing = facingLeft ? Direction.LEFT : Direction.RIGHT;
        long runTick = System.nanoTime() / RUN_FRAME_NANOS;
        BufferedImage sprite = catSpriteLookup.sprite(player.character(), facing, player.walking(), runTick);
        TrainSpriteRenderer.drawAt(cell, sprite, spriteLeft, spriteTop, SPRITE_SIZE);
    }

    private static void drawFootCircle(Graphics2D cell, TrainPlayer player, boolean facingLeft) {
        Ellipse2D footCircle = footCircleUnder(player, facingLeft);
        cell.setColor(FOOT_CIRCLE_FILL);
        cell.fill(footCircle);
        cell.setColor(FOOT_CIRCLE_LINE);
        cell.setStroke(FOOT_CIRCLE_STROKE);
        cell.draw(footCircle);
    }

    // 걷는 그림은 발이 뛰어올라도 원은 바닥에 둔다.
    private static Ellipse2D footCircleUnder(TrainPlayer player, boolean facingLeft) {
        double centerOffsetX = facingLeft ? -FOOT_CIRCLE_CENTER_OFFSET_X : FOOT_CIRCLE_CENTER_OFFSET_X;
        double circleLeft = player.x() + centerOffsetX - FOOT_CIRCLE_WIDTH / 2;
        double circleTop = player.y() - FOOT_CIRCLE_CENTER_RISE - FOOT_CIRCLE_HEIGHT / 2;
        return new Ellipse2D.Double(circleLeft, circleTop, FOOT_CIRCLE_WIDTH, FOOT_CIRCLE_HEIGHT);
    }
}
