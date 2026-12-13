package networkgame.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LobbyReadinessTest {
    @Test
    @DisplayName("가장 먼저 입장한 참가자가 방장이 된다")
    void firstJoinedIsHost() {
        // given
        LobbyReadiness readiness = new LobbyReadiness();
        readiness.joinNotReady(2);
        readiness.joinNotReady(0);

        // when
        OptionalInt hostId = readiness.hostId();

        // then
        assertThat(hostId).hasValue(2);
    }

    @Test
    @DisplayName("참가자가 없으면 방장도 없다")
    void noHostWhenEmpty() {
        // given
        LobbyReadiness readiness = new LobbyReadiness();

        // when
        OptionalInt hostId = readiness.hostId();

        // then
        assertThat(hostId).isEmpty();
    }

    @Test
    @DisplayName("방장이 나가면 남은 참가자 중 다음 입장자가 방장이 된다")
    void nextJoinedBecomesHostWhenHostLeaves() {
        // given
        LobbyReadiness readiness = new LobbyReadiness();
        readiness.joinNotReady(2);
        readiness.joinNotReady(0);
        readiness.joinNotReady(1);

        // when
        readiness.leave(2);

        // then
        assertThat(readiness.hostId()).hasValue(0);
    }

    @Test
    @DisplayName("입장 순서 목록은 들어온 순서를 유지한다")
    void keepsEntryOrder() {
        // given
        LobbyReadiness readiness = new LobbyReadiness();
        readiness.joinNotReady(3);
        readiness.joinNotReady(1);
        readiness.joinNotReady(2);

        // when
        readiness.leave(1);

        // then
        assertThat(readiness.playerIdsInEntryOrder()).containsExactly(3, 2);
    }

    @Test
    @DisplayName("방장은 준비한 것으로 본다")
    void hostIsReady() {
        // given
        LobbyReadiness readiness = new LobbyReadiness();
        readiness.joinNotReady(0);

        // when
        boolean ready = readiness.isReadyOrHost(0);

        // then
        assertThat(ready).isTrue();
    }

    @Test
    @DisplayName("새 참가자는 준비하지 않은 상태로 들어온다")
    void newGuestIsNotReady() {
        // given
        LobbyReadiness readiness = new LobbyReadiness();
        readiness.joinNotReady(0);

        // when
        readiness.joinNotReady(1);

        // then
        assertThat(readiness.isReadyOrHost(1)).isFalse();
    }

    @Test
    @DisplayName("방장이 아닌 참가자가 준비하면 준비 상태가 된다")
    void guestBecomesReady() {
        // given
        LobbyReadiness readiness = new LobbyReadiness();
        readiness.joinNotReady(0);
        readiness.joinNotReady(1);

        // when
        boolean changed = readiness.tryChangeGuestReady(1, true);

        // then
        assertThat(changed).isTrue();
        assertThat(readiness.isReadyOrHost(1)).isTrue();
    }

    @Test
    @DisplayName("준비한 참가자가 취소하면 준비하지 않은 상태가 된다")
    void guestCancelsReady() {
        // given
        LobbyReadiness readiness = new LobbyReadiness();
        readiness.joinNotReady(0);
        readiness.joinNotReady(1);
        readiness.tryChangeGuestReady(1, true);

        // when
        boolean changed = readiness.tryChangeGuestReady(1, false);

        // then
        assertThat(changed).isTrue();
        assertThat(readiness.isReadyOrHost(1)).isFalse();
    }

    @Test
    @DisplayName("이미 준비한 참가자의 같은 준비 요청은 바뀐 것이 없다고 알린다")
    void sameReadyIsUnchanged() {
        // given
        LobbyReadiness readiness = new LobbyReadiness();
        readiness.joinNotReady(0);
        readiness.joinNotReady(1);
        readiness.tryChangeGuestReady(1, true);

        // when
        boolean changed = readiness.tryChangeGuestReady(1, true);

        // then
        assertThat(changed).isFalse();
    }

    @Test
    @DisplayName("방장의 준비 취소 요청은 무시한다")
    void hostCannotCancelReady() {
        // given
        LobbyReadiness readiness = new LobbyReadiness();
        readiness.joinNotReady(0);

        // when
        boolean changed = readiness.tryChangeGuestReady(0, false);

        // then
        assertThat(changed).isFalse();
        assertThat(readiness.isReadyOrHost(0)).isTrue();
    }

    @Test
    @DisplayName("입장하지 않은 참가자의 준비 요청은 무시한다")
    void unknownPlayerCannotBecomeReady() {
        // given
        LobbyReadiness readiness = new LobbyReadiness();
        readiness.joinNotReady(0);

        // when
        boolean changed = readiness.tryChangeGuestReady(3, true);

        // then
        assertThat(changed).isFalse();
        assertThat(readiness.readyOrHostIdsInEntryOrder()).containsExactly(0);
    }

    @Test
    @DisplayName("준비한 참가자가 나갔다가 다시 들어오면 준비하지 않은 상태다")
    void rejoinedGuestIsNotReady() {
        // given
        LobbyReadiness readiness = new LobbyReadiness();
        readiness.joinNotReady(0);
        readiness.joinNotReady(1);
        readiness.tryChangeGuestReady(1, true);
        readiness.leave(1);

        // when
        readiness.joinNotReady(1);

        // then
        assertThat(readiness.isReadyOrHost(1)).isFalse();
    }

    @Test
    @DisplayName("준비한 참가자 목록은 방장을 포함해 입장 순서대로 돌려준다")
    void readyIdsInEntryOrder() {
        // given
        LobbyReadiness readiness = new LobbyReadiness();
        readiness.joinNotReady(2);
        readiness.joinNotReady(0);
        readiness.joinNotReady(3);
        readiness.joinNotReady(1);
        readiness.tryChangeGuestReady(1, true);
        readiness.tryChangeGuestReady(0, true);

        // when
        List<Integer> readyIds = readiness.readyOrHostIdsInEntryOrder();

        // then
        assertThat(readyIds).containsExactly(2, 0, 1);
    }

    @Test
    @DisplayName("로비로 돌아오면 방장을 뺀 모두가 준비하지 않은 상태가 된다")
    void resetReadyOnReturnToLobby() {
        // given
        LobbyReadiness readiness = new LobbyReadiness();
        readiness.joinNotReady(0);
        readiness.joinNotReady(1);
        readiness.joinNotReady(2);
        readiness.tryChangeGuestReady(1, true);
        readiness.tryChangeGuestReady(2, true);

        // when
        readiness.resetGuestsToNotReady();

        // then
        assertThat(readiness.readyOrHostIdsInEntryOrder()).containsExactly(0);
    }

    @Test
    @DisplayName("방장이 나가면 준비하지 않았던 다음 입장자가 방장이 되어 준비한 것으로 보인다")
    void promotedHostIsReady() {
        // given
        LobbyReadiness readiness = new LobbyReadiness();
        readiness.joinNotReady(0);
        readiness.joinNotReady(1);
        readiness.joinNotReady(2);

        // when
        readiness.leave(0);

        // then
        assertThat(readiness.readyOrHostIdsInEntryOrder()).containsExactly(1);
    }

    @Test
    @DisplayName("2명 이상이 모두 준비했을 때 방장의 시작 요청을 허용한다")
    void hostStartsWhenAllReady() {
        // given
        LobbyReadiness readiness = new LobbyReadiness();
        readiness.joinNotReady(0);
        readiness.joinNotReady(1);
        readiness.tryChangeGuestReady(1, true);

        // when
        LobbyReadiness.StartCheck check = readiness.checkStartRequestFrom(0);

        // then
        assertThat(check).isEqualTo(LobbyReadiness.StartCheck.ALLOWED);
    }

    @Test
    @DisplayName("방장이 아닌 참가자의 시작 요청은 거절한다")
    void guestCannotStart() {
        // given
        LobbyReadiness readiness = new LobbyReadiness();
        readiness.joinNotReady(0);
        readiness.joinNotReady(1);
        readiness.tryChangeGuestReady(1, true);

        // when
        LobbyReadiness.StartCheck check = readiness.checkStartRequestFrom(1);

        // then
        assertThat(check).isEqualTo(LobbyReadiness.StartCheck.NOT_HOST);
    }

    @Test
    @DisplayName("입장하지 않은 참가자의 시작 요청은 방장이 아니라서 거절한다")
    void unknownPlayerCannotStart() {
        // given
        LobbyReadiness readiness = new LobbyReadiness();
        readiness.joinNotReady(0);
        readiness.joinNotReady(1);
        readiness.tryChangeGuestReady(1, true);

        // when
        LobbyReadiness.StartCheck check = readiness.checkStartRequestFrom(3);

        // then
        assertThat(check).isEqualTo(LobbyReadiness.StartCheck.NOT_HOST);
    }

    @Test
    @DisplayName("방장 혼자일 때의 시작 요청은 인원 부족으로 거절한다")
    void hostAloneCannotStart() {
        // given
        LobbyReadiness readiness = new LobbyReadiness();
        readiness.joinNotReady(0);

        // when
        LobbyReadiness.StartCheck check = readiness.checkStartRequestFrom(0);

        // then
        assertThat(check).isEqualTo(LobbyReadiness.StartCheck.NOT_ENOUGH_PLAYERS);
    }

    @Test
    @DisplayName("준비하지 않은 참가자가 있으면 방장의 시작 요청을 거절한다")
    void cannotStartUntilAllReady() {
        // given
        LobbyReadiness readiness = new LobbyReadiness();
        readiness.joinNotReady(0);
        readiness.joinNotReady(1);
        readiness.joinNotReady(2);
        readiness.tryChangeGuestReady(1, true);

        // when
        LobbyReadiness.StartCheck check = readiness.checkStartRequestFrom(0);

        // then
        assertThat(check).isEqualTo(LobbyReadiness.StartCheck.NOT_ALL_READY);
    }

    @Test
    @DisplayName("방장이 나간 뒤에는 새 방장의 시작 요청만 허용한다")
    void newHostStartsAfterHostLeaves() {
        // given
        LobbyReadiness readiness = new LobbyReadiness();
        readiness.joinNotReady(0);
        readiness.joinNotReady(1);
        readiness.joinNotReady(2);
        readiness.tryChangeGuestReady(2, true);
        readiness.leave(0);

        // when
        LobbyReadiness.StartCheck check = readiness.checkStartRequestFrom(1);

        // then
        assertThat(check).isEqualTo(LobbyReadiness.StartCheck.ALLOWED);
    }
}
