package networkgame.game.train;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import networkgame.game.train.carriage.TrainCarriage;
import networkgame.game.train.rules.TrainRules;
import networkgame.protocol.Direction;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.PlayerInfo;
import networkgame.protocol.ServerMsg;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TrainTimeLimitTest {
    private static final long TIME_LIMIT_MILLIS = TrainRules.TIME_LIMIT_MILLIS;
    private static final int PLAYER_ID = 7;

    private TrainMatch trainMatch;

    @BeforeEach
    void createMatch() {
        trainMatch = new TrainMatch(
                List.of(
                        new PlayerInfo(PLAYER_ID, "첫째", 0, 0, 0, Direction.DOWN),
                        new PlayerInfo(3, "둘째", 1, 0, 0, Direction.DOWN)),
                new SplittableRandom(1));
    }

    @Test
    @DisplayName("제한 시간 전에는 결과가 없다")
    void hasNoResultBeforeLimit() {
        // when
        trainMatch.updateGame(TIME_LIMIT_MILLIS - 1);

        // then
        assertThat(trainMatch.resultIfReady()).isEmpty();
    }

    @Test
    @DisplayName("제한 시간에 도달하면 열차 결과가 나온다")
    void hasTrainResultAtLimit() {
        // when
        trainMatch.updateGame(TIME_LIMIT_MILLIS);

        // then
        assertThat(trainMatch.resultIfReady().map(ServerMsg.GameResult::gameType))
                .contains(MiniGameType.TRAIN);
    }

    @Test
    @DisplayName("마감 뒤에는 방향키를 눌러도 움직이지 않는다")
    void staysAfterTimeUp() {
        // given
        trainMatch.updateGame(TIME_LIMIT_MILLIS);
        trainMatch.setPressedDirections(PLAYER_ID, Set.of(Direction.RIGHT));

        // when
        trainMatch.updateGame(1_000);

        // then
        assertThat(footX()).isEqualTo(TrainCarriage.START.x());
    }

    @Test
    @DisplayName("마감을 넘기는 갱신은 남은 시간만큼만 걷는다")
    void walksOnlyRemainingTime() {
        // given
        trainMatch.updateGame(TIME_LIMIT_MILLIS - 500);
        trainMatch.setPressedDirections(PLAYER_ID, Set.of(Direction.RIGHT));

        // when
        trainMatch.updateGame(1_000);

        // then
        double halfSecondWalk = TrainRules.PLAYER_PIXELS_PER_SECOND / 2;
        assertThat(footX()).isEqualTo(TrainCarriage.START.x() + halfSecondWalk);
    }

    private double footX() {
        return trainMatch.participants().stream()
                .filter(participant -> participant.playerId() == PLAYER_ID)
                .findFirst()
                .orElseThrow()
                .footPosition()
                .x();
    }
}
