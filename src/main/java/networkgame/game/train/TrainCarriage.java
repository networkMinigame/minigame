package networkgame.game.train;

import java.util.List;
import networkgame.protocol.Direction;

/** 좌표는 resources/train/layout.json의 객차 픽셀이고, 위치는 양발 사이의 바닥점이다. */
public final class TrainCarriage {
    public static final int MIN_PLAYERS = 2;
    public static final int MAX_PLAYERS = 4;

    public static final FootPosition ENTRY = new FootPosition(91, 676);
    // 첫 화면(카메라 폭 1280)의 가운데다.
    public static final FootPosition START = new FootPosition(640, ENTRY.y());
    // START 메시지에는 방향이 없어서 클라이언트도 이 방향으로 시작한다.
    public static final Direction START_FACING = Direction.RIGHT;
    public static final double PLAYER_MIN_X = ENTRY.x();
    public static final double PLAYER_MAX_X = 1800;
    // 실제로 움직여 보며 정할 임시값이다.
    public static final double PLAYER_PIXELS_PER_SECOND = 400;

    public static final double FLOOR_MIN_X = 200;
    public static final double FLOOR_MAX_X = 1800;
    public static final double FLOOR_MIN_Y = 570;
    // 1P가 걷는 줄(START.y)보다 안쪽이라 승객이 1P 앞에 서지 않는다.
    public static final double FLOOR_MAX_Y = 650;

    public static final int MIN_PASSENGERS = 15;
    public static final int MAX_PASSENGERS = 20;

    // 두 승객 그림이 겹친 넓이는 작은 쪽 그림 넓이의 이 비율까지 허락한다.
    // 바닥 y 570~650에 20마리를 3,000번 배치해 실패가 없던 비율이다.
    public static final double PASSENGER_MAX_OVERLAP_RATIO = 0.5;

    public static final int PASSENGER_APPEARANCE_COUNT = 4;

    // 승객 자리마다 이 확률로 바닥을 고르고, 나머지는 빈 좌석을 고른다.
    public static final double FLOOR_PICK_RATIO = 0.5;
    // 출처: resources/train/carriage.png. 발은 쿠션 위, 깊이는 좌석 다리가 바닥에 닿는 y, 방향은 등받이 반대쪽이다.
    private static final double SEAT_FOOT_Y = 495;
    private static final double SEAT_DEPTH_Y = 585;
    public static final List<PassengerSpot> SEATS = List.of(
            seatAt(315, Direction.RIGHT),
            seatAt(665, Direction.RIGHT),
            seatAt(930, Direction.LEFT),
            seatAt(1270, Direction.RIGHT),
            seatAt(1510, Direction.RIGHT),
            seatAt(1790, Direction.LEFT));

    public record FootPosition(double x, double y) {}

    private TrainCarriage() {}

    private static PassengerSpot seatAt(double footX, Direction facing) {
        return new PassengerSpot(new FootPosition(footX, SEAT_FOOT_Y), SEAT_DEPTH_Y, facing);
    }

    public static boolean canStartWith(int playerCount) {
        return playerCount >= MIN_PLAYERS && playerCount <= MAX_PLAYERS;
    }

    public static boolean isOnFloor(FootPosition foot) {
        return foot.x() >= FLOOR_MIN_X && foot.x() <= FLOOR_MAX_X && foot.y() >= FLOOR_MIN_Y && foot.y() <= FLOOR_MAX_Y;
    }
}
