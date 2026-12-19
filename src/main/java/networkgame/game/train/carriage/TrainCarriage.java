package networkgame.game.train.carriage;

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
    // 시작 위치에서 객차를 한 번 훑고(약 5.7초) 조금 남는 시간이다.
    public static final long TIME_LIMIT_MILLIS = 10_000;

    public static final int MIN_PASSENGERS = 15;
    public static final int MAX_PASSENGERS = 20;

    // 두 승객 그림이 겹친 넓이는 작은 쪽 그림 넓이의 이 비율까지 허락한다.
    // 바닥 y 570~650에 20마리를 3,000번 배치해 실패가 없던 비율이다.
    public static final double PASSENGER_MAX_OVERLAP_RATIO = 0.5;

    public static final int PASSENGER_APPEARANCE_COUNT = 4;

    // 승객 자리마다 이 확률로 바닥을 고르고, 나머지는 바닥 밖 자리 종류를 고르게 고른다.
    public static final double FLOOR_PICK_RATIO = 0.5;

    // 아래 자리 좌표의 출처는 resources/train/carriage.png다.
    private static final List<Direction> ANY_FACING = List.of(Direction.values());
    // 바닥은 1P가 걷는 줄(START.y)보다 안쪽이라 승객이 1P 앞에 서지 않는다. 바닥 승객의 깊이는 발 y다.
    public static final PlaceArea FLOOR_AREA =
            new PlaceArea(PassengerPlace.FLOOR, List.of(new XSpan(200, 1800)), 570, 650, footY -> footY, ANY_FACING);
    // 창가와 짐칸은 벽에 붙어 있어 깊이가 벽 아래 y다.
    public static final double WALL_DEPTH_Y = 545;
    // 창가는 커튼 사이 창틀 위이고 창밖을 본다.
    public static final PlaceArea WINDOW_AREA = new PlaceArea(
            PassengerPlace.WINDOW,
            List.of(new XSpan(320, 460), new XSpan(720, 880), new XSpan(1140, 1300), new XSpan(1560, 1730)),
            378,
            378,
            footY -> WALL_DEPTH_Y,
            List.of(Direction.UP));
    // 짐칸은 선반 위이고, 1250~1400에는 가방이 있어 비운다.
    public static final PlaceArea RACK_AREA = new PlaceArea(
            PassengerPlace.RACK,
            List.of(new XSpan(250, 1200), new XSpan(1450, 1800)),
            140,
            140,
            footY -> WALL_DEPTH_Y,
            ANY_FACING);
    public static final double AIR_DEPTH_Y = 560;
    // 공중은 창가와 겹치지 않게 창 사이 벽 기둥 앞에만 뜬다. 두 그림의 반너비 합이 약 108px이라
    // 구간 끝은 가장 가까운 창가 구간 끝에서 110px 떨어뜨린다.
    public static final PlaceArea AIR_AREA = new PlaceArea(
            PassengerPlace.AIR,
            List.of(new XSpan(570, 610), new XSpan(1000, 1030), new XSpan(1415, 1450)),
            200,
            330,
            footY -> AIR_DEPTH_Y,
            ANY_FACING);
    // 좌석 발은 쿠션 위, 깊이는 좌석 다리가 바닥에 닿는 y, 방향은 등받이 반대쪽이다.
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

    public record XSpan(double minX, double maxX) {
        public boolean contains(double x) {
            return x >= minX && x <= maxX;
        }
    }

    private TrainCarriage() {}

    private static PassengerSpot seatAt(double footX, Direction facing) {
        return new PassengerSpot(PassengerPlace.SEAT, new FootPosition(footX, SEAT_FOOT_Y), SEAT_DEPTH_Y, facing);
    }

    public static boolean canStartWith(int playerCount) {
        return playerCount >= MIN_PLAYERS && playerCount <= MAX_PLAYERS;
    }
}
