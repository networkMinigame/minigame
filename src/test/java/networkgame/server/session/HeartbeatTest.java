package networkgame.server.session;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import networkgame.protocol.ServerMsg;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class HeartbeatTest {
    private final Heartbeat heartbeat = new Heartbeat();

    @Test
    @DisplayName("첫 확인 뒤 3초가 되기 전에는 PING을 보내지 않는다")
    void doesNotPingBeforeInterval() {
        // given
        heartbeat.watch(100, 0);
        heartbeat.pingIfDue(0);

        // when
        List<Outbound> outbounds = heartbeat.pingIfDue(2_999);

        // then
        assertThat(outbounds).isEmpty();
    }

    @Test
    @DisplayName("3초가 되면 입장한 세션 모두에게 같은 시각의 PING을 보낸다")
    void pingsWatchedSessions() {
        // given
        heartbeat.watch(100, 0);
        heartbeat.watch(200, 0);
        heartbeat.pingIfDue(0);

        // when
        List<Outbound> outbounds = heartbeat.pingIfDue(3_000);

        // then
        assertThat(outbounds).containsExactly(new Outbound.Send(List.of(100L, 200L), new ServerMsg.Ping(3_000)));
    }

    @Test
    @DisplayName("PING을 보낸 뒤 다시 3초가 되기 전에는 보내지 않는다")
    void waitsBeforeNextPing() {
        // given
        heartbeat.watch(100, 0);
        heartbeat.pingIfDue(0);
        heartbeat.pingIfDue(3_000);

        // when
        List<Outbound> outbounds = heartbeat.pingIfDue(5_999);

        // then
        assertThat(outbounds).isEmpty();
    }

    @Test
    @DisplayName("다음 3초 주기에는 새 시각의 PING을 보낸다")
    void sendsNextPing() {
        // given
        heartbeat.watch(100, 0);
        heartbeat.pingIfDue(0);
        heartbeat.pingIfDue(3_000);

        // when
        List<Outbound> outbounds = heartbeat.pingIfDue(6_000);

        // then
        assertThat(outbounds).containsExactly(Outbound.Send.to(100, new ServerMsg.Ping(6_000)));
    }

    @Test
    @DisplayName("입장한 세션이 없으면 PING을 보내지 않는다")
    void doesNotPingWithoutWatchedSession() {
        // given
        heartbeat.pingIfDue(0);

        // when
        List<Outbound> outbounds = heartbeat.pingIfDue(3_000);

        // then
        assertThat(outbounds).isEmpty();
    }

    @Test
    @DisplayName("퇴장한 세션에는 PING을 보내지 않는다")
    void doesNotPingForgottenSession() {
        // given
        heartbeat.watch(100, 0);
        heartbeat.watch(200, 0);
        heartbeat.forget(100);
        heartbeat.pingIfDue(0);

        // when
        List<Outbound> outbounds = heartbeat.pingIfDue(3_000);

        // then
        assertThat(outbounds).containsExactly(Outbound.Send.to(200, new ServerMsg.Ping(3_000)));
    }

    @ParameterizedTest
    @CsvSource({"9999, false", "10000, true"})
    @DisplayName("입장한 시각부터 10초가 지나면 처음으로 응답 시간이 만료된다")
    void startsResponseWaitOnWatch(long elapsedMillis, boolean expired) {
        // given
        long joinedAt = 1_000;
        heartbeat.watch(100, joinedAt);

        // when
        List<Long> timedOut = heartbeat.timedOutSessionIds(joinedAt + elapsedMillis);

        // then
        assertThat(timedOut).isEqualTo(expired ? List.of(100L) : List.of());
    }

    @ParameterizedTest
    @CsvSource({"9999, false", "10000, true"})
    @DisplayName("PONG을 처리한 시각부터 10초가 지나면 응답 시간이 만료된다")
    void recordsPongProcessingTime(long elapsedMillis, boolean expired) {
        // given
        long pongAt = 3_100;
        heartbeat.watch(100, 0);
        heartbeat.recordPong(100, pongAt);

        // when
        List<Long> timedOut = heartbeat.timedOutSessionIds(pongAt + elapsedMillis);

        // then
        assertThat(timedOut).isEqualTo(expired ? List.of(100L) : List.of());
    }

    @Test
    @DisplayName("PONG을 보낸 세션의 응답 시각만 갱신한다")
    void keepsOtherSessionResponseTime() {
        // given
        heartbeat.watch(100, 0);
        heartbeat.watch(200, 0);

        heartbeat.recordPong(100, 3_100);

        // when
        List<Long> timedOut = heartbeat.timedOutSessionIds(10_000);

        // then
        assertThat(timedOut).containsExactly(200L);
    }

    @Test
    @DisplayName("입장 전 PONG은 응답 기록을 만들지 않는다")
    void ignoresPongBeforeWatch() {
        // given
        heartbeat.recordPong(100, 1_000);

        // when
        List<Long> timedOut = heartbeat.timedOutSessionIds(14_000);

        // then
        assertThat(timedOut).isEmpty();
    }

    @Test
    @DisplayName("퇴장하면 응답 시각 기록도 제거한다")
    void removesResponseTimeOnForget() {
        // given
        heartbeat.watch(100, 0);

        heartbeat.forget(100);

        // when
        List<Long> timedOut = heartbeat.timedOutSessionIds(14_000);

        // then
        assertThat(timedOut).isEmpty();
    }

    @Test
    @DisplayName("퇴장 뒤 늦게 들어온 PONG은 응답 기록을 되살리지 않는다")
    void ignoresPongAfterForget() {
        // given
        heartbeat.watch(100, 0);
        heartbeat.forget(100);

        heartbeat.recordPong(100, 3_200);

        // when
        List<Long> timedOut = heartbeat.timedOutSessionIds(14_000);

        // then
        assertThat(timedOut).isEmpty();
    }

    @Test
    @DisplayName("응답 뒤 10초 직전에는 시간 초과가 아니다")
    void keepsBeforeTimeout() {
        // given
        heartbeat.watch(100, 0);

        // when
        List<Long> timedOut = heartbeat.timedOutSessionIds(9_999);

        // then
        assertThat(timedOut).isEmpty();
    }

    @Test
    @DisplayName("응답 없이 10초가 지나면 시간 초과다")
    void timesOutAfterTenSeconds() {
        // given
        heartbeat.watch(100, 0);
        heartbeat.watch(200, 5_000);

        // when
        List<Long> timedOut = heartbeat.timedOutSessionIds(10_000);

        // then
        assertThat(timedOut).containsExactly(100L);
    }

    @Test
    @DisplayName("PONG을 받으면 응답 대기 시간을 다시 센다")
    void pongExtendsTimeout() {
        // given
        heartbeat.watch(100, 0);
        heartbeat.recordPong(100, 9_000);

        // when
        List<Long> timedOut = heartbeat.timedOutSessionIds(10_000);

        // then
        assertThat(timedOut).isEmpty();
    }
}
