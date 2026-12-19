package networkgame.protocol;

/** 열차 승객 한 마리다. 발 좌표는 객차 픽셀 기준 발밑 가운데이고, depthY는 크기와 그리는 순서를 정하는 깊이다. */
public record PassengerState(
        int id, int appearance, double footX, double footY, double depthY, Direction facingDirection) {}
