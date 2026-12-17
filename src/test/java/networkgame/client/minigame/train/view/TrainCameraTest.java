package networkgame.client.minigame.train.view;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TrainCameraTest {

    @Test
    @DisplayName("1P가 객차 가운데쯤이면 1P를 화면 가운데에 둔다")
    void centersOnPlayer() {
        // given
        double footX = 1000;

        // when
        double cameraLeftX = TrainCamera.leftXFollowing(footX);

        // then
        assertThat(cameraLeftX).isEqualTo(footX - TrainCamera.VIEW_WIDTH / 2.0);
    }

    @Test
    @DisplayName("1P가 입구 근처면 카메라는 객차 왼쪽 끝에서 멈춘다")
    void stopsAtLeftEnd() {
        // given
        double footX = 91;

        // when
        double cameraLeftX = TrainCamera.leftXFollowing(footX);

        // then
        assertThat(cameraLeftX).isZero();
    }

    @Test
    @DisplayName("1P가 객차 오른쪽 끝 근처면 카메라는 오른쪽 끝에서 멈춘다")
    void stopsAtRightEnd() {
        // given
        double footX = TrainCamera.WORLD_WIDTH - 10;

        // when
        double cameraLeftX = TrainCamera.leftXFollowing(footX);

        // then
        assertThat(cameraLeftX).isEqualTo(TrainCamera.WORLD_WIDTH - TrainCamera.VIEW_WIDTH);
    }
}
