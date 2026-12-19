package networkgame.server.lobby;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LobbyHostAndReadyTest {
    @Test
    @DisplayName("가장 먼저 입장한 참가자가 방장이 된다")
    void firstJoinedIsHost() {
        // given
        LobbyHostAndReady hostAndReady = new LobbyHostAndReady();
        hostAndReady.joinNotReady(2);
        hostAndReady.joinNotReady(0);

        // when
        OptionalInt hostId = hostAndReady.hostId();

        // then
        assertThat(hostId).hasValue(2);
    }

    @Test
    @DisplayName("참가자가 없으면 방장도 없다")
    void noHostWhenEmpty() {
        // given
        LobbyHostAndReady hostAndReady = new LobbyHostAndReady();

        // when
        OptionalInt hostId = hostAndReady.hostId();

        // then
        assertThat(hostId).isEmpty();
    }

    @Test
    @DisplayName("방장이 나가면 남은 참가자 중 다음 입장자가 방장이 된다")
    void nextJoinedBecomesHostWhenHostLeaves() {
        // given
        LobbyHostAndReady hostAndReady = new LobbyHostAndReady();
        hostAndReady.joinNotReady(2);
        hostAndReady.joinNotReady(0);
        hostAndReady.joinNotReady(1);

        // when
        hostAndReady.leave(2);

        // then
        assertThat(hostAndReady.hostId()).hasValue(0);
    }

    @Test
    @DisplayName("입장 순서 목록은 들어온 순서를 유지한다")
    void keepsEntryOrder() {
        // given
        LobbyHostAndReady hostAndReady = new LobbyHostAndReady();
        hostAndReady.joinNotReady(3);
        hostAndReady.joinNotReady(1);
        hostAndReady.joinNotReady(2);

        // when
        hostAndReady.leave(1);

        // then
        assertThat(hostAndReady.playerIdsInEntryOrder()).containsExactly(3, 2);
    }

    @Test
    @DisplayName("방장은 준비한 것으로 본다")
    void hostIsReady() {
        // given
        LobbyHostAndReady hostAndReady = new LobbyHostAndReady();
        hostAndReady.joinNotReady(0);

        // when
        boolean ready = hostAndReady.isReadyOrHost(0);

        // then
        assertThat(ready).isTrue();
    }

    @Test
    @DisplayName("새 참가자는 준비하지 않은 상태로 들어온다")
    void newGuestIsNotReady() {
        // given
        LobbyHostAndReady hostAndReady = new LobbyHostAndReady();
        hostAndReady.joinNotReady(0);

        // when
        hostAndReady.joinNotReady(1);

        // then
        assertThat(hostAndReady.isReadyOrHost(1)).isFalse();
    }

    @Test
    @DisplayName("방장이 아닌 참가자가 준비하면 준비 상태가 된다")
    void guestBecomesReady() {
        // given
        LobbyHostAndReady hostAndReady = new LobbyHostAndReady();
        hostAndReady.joinNotReady(0);
        hostAndReady.joinNotReady(1);

        // when
        var change = hostAndReady.changeGuestReady(1, true);

        // then
        assertThat(change).isEqualTo(LobbyHostAndReady.ReadyChange.CHANGED);
        assertThat(hostAndReady.isReadyOrHost(1)).isTrue();
    }

    @Test
    @DisplayName("준비한 참가자가 취소하면 준비하지 않은 상태가 된다")
    void guestCancelsReady() {
        // given
        LobbyHostAndReady hostAndReady = new LobbyHostAndReady();
        hostAndReady.joinNotReady(0);
        hostAndReady.joinNotReady(1);
        hostAndReady.changeGuestReady(1, true);

        // when
        var change = hostAndReady.changeGuestReady(1, false);

        // then
        assertThat(change).isEqualTo(LobbyHostAndReady.ReadyChange.CHANGED);
        assertThat(hostAndReady.isReadyOrHost(1)).isFalse();
    }

    @Test
    @DisplayName("이미 준비한 참가자의 같은 준비 요청은 바뀐 것이 없다고 알린다")
    void sameReadyIsUnchanged() {
        // given
        LobbyHostAndReady hostAndReady = new LobbyHostAndReady();
        hostAndReady.joinNotReady(0);
        hostAndReady.joinNotReady(1);
        hostAndReady.changeGuestReady(1, true);

        // when
        var change = hostAndReady.changeGuestReady(1, true);

        // then
        assertThat(change).isEqualTo(LobbyHostAndReady.ReadyChange.UNCHANGED);
    }

    @Test
    @DisplayName("방장의 준비 취소 요청은 무시한다")
    void hostCannotCancelReady() {
        // given
        LobbyHostAndReady hostAndReady = new LobbyHostAndReady();
        hostAndReady.joinNotReady(0);

        // when
        var change = hostAndReady.changeGuestReady(0, false);

        // then
        assertThat(change).isEqualTo(LobbyHostAndReady.ReadyChange.HOST);
        assertThat(hostAndReady.isReadyOrHost(0)).isTrue();
    }

    @Test
    @DisplayName("입장하지 않은 참가자의 준비 요청은 무시한다")
    void unknownPlayerCannotBecomeReady() {
        // given
        LobbyHostAndReady hostAndReady = new LobbyHostAndReady();
        hostAndReady.joinNotReady(0);

        // when
        var change = hostAndReady.changeGuestReady(3, true);

        // then
        assertThat(change).isEqualTo(LobbyHostAndReady.ReadyChange.NOT_JOINED);
        assertThat(hostAndReady.readyOrHostIdsInEntryOrder()).containsExactly(0);
    }

    @Test
    @DisplayName("준비한 참가자가 나갔다가 다시 들어오면 준비하지 않은 상태다")
    void rejoinedGuestIsNotReady() {
        // given
        LobbyHostAndReady hostAndReady = new LobbyHostAndReady();
        hostAndReady.joinNotReady(0);
        hostAndReady.joinNotReady(1);
        hostAndReady.changeGuestReady(1, true);
        hostAndReady.leave(1);

        // when
        hostAndReady.joinNotReady(1);

        // then
        assertThat(hostAndReady.isReadyOrHost(1)).isFalse();
    }

    @Test
    @DisplayName("준비한 참가자 목록은 방장을 포함해 입장 순서대로 돌려준다")
    void readyIdsInEntryOrder() {
        // given
        LobbyHostAndReady hostAndReady = new LobbyHostAndReady();
        hostAndReady.joinNotReady(2);
        hostAndReady.joinNotReady(0);
        hostAndReady.joinNotReady(3);
        hostAndReady.joinNotReady(1);
        hostAndReady.changeGuestReady(1, true);
        hostAndReady.changeGuestReady(0, true);

        // when
        List<Integer> readyIds = hostAndReady.readyOrHostIdsInEntryOrder();

        // then
        assertThat(readyIds).containsExactly(2, 0, 1);
    }

    @Test
    @DisplayName("로비로 돌아오면 방장을 뺀 모두가 준비하지 않은 상태가 된다")
    void resetReadyOnReturnToLobby() {
        // given
        LobbyHostAndReady hostAndReady = new LobbyHostAndReady();
        hostAndReady.joinNotReady(0);
        hostAndReady.joinNotReady(1);
        hostAndReady.joinNotReady(2);
        hostAndReady.changeGuestReady(1, true);
        hostAndReady.changeGuestReady(2, true);

        // when
        hostAndReady.resetGuestsToNotReady();

        // then
        assertThat(hostAndReady.readyOrHostIdsInEntryOrder()).containsExactly(0);
    }

    @Test
    @DisplayName("방장이 나가면 준비하지 않았던 다음 입장자가 방장이 되어 준비한 것으로 보인다")
    void promotedHostIsReady() {
        // given
        LobbyHostAndReady hostAndReady = new LobbyHostAndReady();
        hostAndReady.joinNotReady(0);
        hostAndReady.joinNotReady(1);
        hostAndReady.joinNotReady(2);

        // when
        hostAndReady.leave(0);

        // then
        assertThat(hostAndReady.readyOrHostIdsInEntryOrder()).containsExactly(1);
    }

    @Test
    @DisplayName("2명 이상이 모두 준비했을 때 방장의 시작 요청을 허용한다")
    void hostStartsWhenAllReady() {
        // given
        LobbyHostAndReady hostAndReady = new LobbyHostAndReady();
        hostAndReady.joinNotReady(0);
        hostAndReady.joinNotReady(1);
        hostAndReady.changeGuestReady(1, true);

        // when
        LobbyHostAndReady.StartCheck check = hostAndReady.checkStartRequestFrom(0);

        // then
        assertThat(check).isEqualTo(LobbyHostAndReady.StartCheck.ALLOWED);
    }

    @Test
    @DisplayName("방장이 아닌 참가자의 시작 요청은 거절한다")
    void guestCannotStart() {
        // given
        LobbyHostAndReady hostAndReady = new LobbyHostAndReady();
        hostAndReady.joinNotReady(0);
        hostAndReady.joinNotReady(1);
        hostAndReady.changeGuestReady(1, true);

        // when
        LobbyHostAndReady.StartCheck check = hostAndReady.checkStartRequestFrom(1);

        // then
        assertThat(check).isEqualTo(LobbyHostAndReady.StartCheck.NOT_HOST);
    }

    @Test
    @DisplayName("입장하지 않은 참가자의 시작 요청은 방장이 아니라서 거절한다")
    void unknownPlayerCannotStart() {
        // given
        LobbyHostAndReady hostAndReady = new LobbyHostAndReady();
        hostAndReady.joinNotReady(0);
        hostAndReady.joinNotReady(1);
        hostAndReady.changeGuestReady(1, true);

        // when
        LobbyHostAndReady.StartCheck check = hostAndReady.checkStartRequestFrom(3);

        // then
        assertThat(check).isEqualTo(LobbyHostAndReady.StartCheck.NOT_HOST);
    }

    @Test
    @DisplayName("방장 혼자일 때의 시작 요청은 인원 부족으로 거절한다")
    void hostAloneCannotStart() {
        // given
        LobbyHostAndReady hostAndReady = new LobbyHostAndReady();
        hostAndReady.joinNotReady(0);

        // when
        LobbyHostAndReady.StartCheck check = hostAndReady.checkStartRequestFrom(0);

        // then
        assertThat(check).isEqualTo(LobbyHostAndReady.StartCheck.NOT_ENOUGH_PLAYERS);
    }

    @Test
    @DisplayName("준비하지 않은 참가자가 있으면 방장의 시작 요청을 거절한다")
    void cannotStartUntilAllReady() {
        // given
        LobbyHostAndReady hostAndReady = new LobbyHostAndReady();
        hostAndReady.joinNotReady(0);
        hostAndReady.joinNotReady(1);
        hostAndReady.joinNotReady(2);
        hostAndReady.changeGuestReady(1, true);

        // when
        LobbyHostAndReady.StartCheck check = hostAndReady.checkStartRequestFrom(0);

        // then
        assertThat(check).isEqualTo(LobbyHostAndReady.StartCheck.NOT_ALL_READY);
    }

    @Test
    @DisplayName("방장이 나간 뒤에는 새 방장의 시작 요청만 허용한다")
    void newHostStartsAfterHostLeaves() {
        // given
        LobbyHostAndReady hostAndReady = new LobbyHostAndReady();
        hostAndReady.joinNotReady(0);
        hostAndReady.joinNotReady(1);
        hostAndReady.joinNotReady(2);
        hostAndReady.changeGuestReady(2, true);
        hostAndReady.leave(0);

        // when
        LobbyHostAndReady.StartCheck check = hostAndReady.checkStartRequestFrom(1);

        // then
        assertThat(check).isEqualTo(LobbyHostAndReady.StartCheck.ALLOWED);
    }
}
