package networkgame.game.dodge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.util.List;
import java.util.Random;
import java.util.Set;
import networkgame.game.dodge.DodgeArena.Position;
import networkgame.protocol.Direction;
import networkgame.protocol.PlayerInfo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DodgeHealthTest {
    @ParameterizedTest
    @CsvSource({"500,2", "1499,2", "1500,1", "1501,1"})
    @DisplayName("첫 피격 1초 뒤부터 다시 목숨이 줄고 무적 중의 피격은 시간을 연장하지 않는다")
    void checksInvulnerabilityBoundary(long now, int expectedLives) {
        // given
        DodgeHealth firstHit = DodgeHealth.initial().afterHit(500);

        // when
        DodgeHealth result = firstHit.afterHit(now);

        // then
        assertThat(result.lives()).isEqualTo(expectedLives);
        assertThat(result.invulnerableUntilMillis()).isEqualTo(expectedLives == 2 ? 1500 : now + 1000);
    }

    @Test
    @DisplayName("목숨을 모두 잃으면 무적이 끝나고 추가 피격도 무시한다")
    void stopsAtZeroLives() {
        // given
        DodgeHealth eliminated =
                DodgeHealth.initial().afterHit(0).afterHit(1000).afterHit(2000);

        // when
        DodgeHealth result = eliminated.afterHit(5000);

        // then
        assertThat(result.lives()).isZero();
        assertThat(result.invulnerableUntilMillis()).isZero();
        assertThat(result.canBeHitAt(5000)).isFalse();
    }

    @Test
    @DisplayName("예고 후 강아지가 지나간 참가자만 목숨을 잃고 상태 조회로 추가 차감되지 않는다")
    void appliesDamagePerPlayer() {
        // given
        DodgeMatch match = match();
        match.updateGame(999);
        DodgeHealth waiting = healthOf(match, 9);

        // when
        match.updateGame(701);
        match.dogCharges();
        match.playerMoveStates();

        // then
        assertThat(waiting.lives()).isEqualTo(3);
        assertThat(healthOf(match, 7)).isEqualTo(DodgeHealth.initial());
        assertThat(healthOf(match, 9)).isEqualTo(new DodgeHealth(2, 2700));
    }

    @Test
    @DisplayName("한 tick에 두 줄의 강아지가 모두 통과해도 목숨은 하나만 줄어든다")
    void losesOneLifeForMultipleContacts() {
        // given
        DodgeMatch match = match();
        match.setPressedDirections(9, Set.of(Direction.LEFT));
        match.updateGame(250);
        match.setPressedDirections(9, Set.of());
        Position player = match.participants().getLast().position();
        long lanesInReach = match.dogCharges().stream()
                .filter(dog -> Math.abs(dog.position().x() - player.x()) <= 0.6)
                .count();

        // when
        match.updateGame(2550);

        // then
        assertThat(lanesInReach).isEqualTo(2);
        assertThat(match.dogCharges()).isEmpty();
        assertThat(healthOf(match, 9).lives()).isEqualTo(2);
    }

    @Test
    @DisplayName("무적 종료를 포함한 긴 tick에서도 종료 전에만 접촉했다면 다시 차감하지 않는다")
    void ignoresEarlierContactWhenInvulnerabilityExpires() {
        // given
        DodgeMatch match = match();
        match.updateGame(1700);
        DodgeHealth firstHit = healthOf(match, 9);

        // when
        match.updateGame(1100);

        // then
        assertThat(firstHit.lives()).isEqualTo(2);
        assertThat(healthOf(match, 9)).isEqualTo(firstHit);
        assertThat(healthOf(match, 9).canBeHitAt(2800)).isTrue();
    }

    @Test
    @DisplayName("퇴장한 참가자는 경기 명단에서 제거된다")
    void removesDepartedParticipant() {
        // given
        DodgeMatch match = match();

        // when
        match.removeParticipant(9);

        // then
        assertThat(match.participants())
                .extracting(DodgeMatch.Participant::playerId)
                .containsExactly(7);
    }

    @Test
    @DisplayName("퇴장한 참가자의 상태는 전송 목록에서 제외된다")
    void excludesDepartedPlayerFromSnapshot() {
        // given
        DodgeMatch match = match();
        match.removeParticipant(9);

        // when
        var states = match.playerMoveStates();

        // then
        assertThat(states).extracting(player -> player.id()).containsExactly(7);
    }

    @Test
    @DisplayName("퇴장 후 도착한 입력은 남은 참가자의 상태에 영향을 주지 않는다")
    void ignoresLateInputAfterDeparture() {
        // given
        DodgeMatch match = match();
        match.setPressedDirections(9, Set.of(Direction.LEFT));
        match.removeParticipant(9);
        var remaining = match.participants();

        // when
        match.setPressedDirections(9, Set.of(Direction.RIGHT));
        match.updateGame(1700);

        // then
        assertThat(match.participants()).isEqualTo(remaining);
    }

    @Test
    @DisplayName("피격된 참가자가 퇴장해도 남은 참가자의 목숨과 무적 상태는 유지된다")
    void preservesRemainingPlayerHealthOnDeparture() {
        // given
        DodgeMatch match = match();
        match.updateGame(1700);

        // when
        match.removeParticipant(9);

        // then
        assertThat(healthOf(match, 7)).isEqualTo(DodgeHealth.initial());
    }

    @ParameterizedTest
    @CsvSource({"1499,false", "1500,true", "1501,true"})
    @DisplayName("강아지와 겹쳐 있어도 무적 종료 시각에 도달한 구간부터만 접촉을 검사한다")
    void checksOnlyVulnerablePartOfTick(long tickEnd, boolean expected) {
        // given
        DogWaves.Dog dog = new DogWaves.Dog(1, Direction.RIGHT, 2, 0, 5);
        PlayerMotion player = PlayerMotion.from(new Position(2.5, 2.5), Set.of());

        // when
        List<PlayerStep> steps = player.stepsBetween(1400, 1500, tickEnd);
        boolean collided = steps.stream().anyMatch(step -> DogCollision.collidesWithPlayer(dog, step));

        // then
        assertThat(collided).isEqualTo(expected);
    }

    @Test
    @DisplayName("벽에서 멈추기 전 구간은 실제 이동 속도로 피격을 판단한다")
    void checksPathBeforeReachingWall() {
        // given
        DogWaves.Dog dog = new DogWaves.Dog(1, Direction.RIGHT, 4, 0, 5);
        PlayerMotion player = PlayerMotion.from(new Position(2.5, 3.0), Set.of(Direction.DOWN));

        // when
        List<PlayerStep> steps = player.stepsBetween(1000, 1000, 2000);
        boolean collided = steps.stream().anyMatch(step -> DogCollision.collidesWithPlayer(dog, step));

        // then
        assertThat(steps).hasSize(2);
        assertThat(collided).isTrue();
    }

    @Test
    @DisplayName("피격된 참가자의 이동 상태에는 남은 목숨 2개를 싣는다")
    void reportsRemainingLivesAfterHit() {
        // given
        DodgeMatch match = match();

        // when
        match.updateGame(1700);

        // then
        assertThat(match.playerMoveStates())
                .extracting(player -> player.id(), player -> player.lives())
                .containsExactly(tuple(7, 3), tuple(9, 2));
    }

    @Test
    @DisplayName("피격 직후에는 맞은 참가자만 무적으로 전송한다")
    void reportsInvulnerabilityAfterHit() {
        // given
        DodgeMatch match = match();

        // when
        match.updateGame(1700);

        // then
        assertThat(match.playerMoveStates())
                .filteredOn(player -> player.invulnerable())
                .extracting(player -> player.id())
                .containsExactly(9);
    }

    @Test
    @DisplayName("피격 1초 뒤에는 무적이 해제된 상태를 전송한다")
    void reportsExpiredInvulnerability() {
        // given
        DodgeMatch match = match();
        match.updateGame(1700);

        // when
        match.updateGame(1000);

        // then
        assertThat(match.playerMoveStates())
                .filteredOn(player -> player.id() == 9)
                .extracting(player -> player.invulnerable())
                .containsExactly(false);
    }

    private static DodgeHealth healthOf(DodgeMatch match, int id) {
        return match.participants().stream()
                .filter(player -> player.playerId() == id)
                .findFirst()
                .orElseThrow()
                .dodgeHealth();
    }

    // 시드 42의 첫 웨이브는 위에서 3, 0, 2번 열로 돌진한다.
    private static DodgeMatch match() {
        return new DodgeMatch(
                List.of(
                        new PlayerInfo(7, "구름", 0, 0, 0, Direction.DOWN),
                        new PlayerInfo(9, "모카", 1, 0, 0, Direction.DOWN)),
                new Random(42));
    }
}
