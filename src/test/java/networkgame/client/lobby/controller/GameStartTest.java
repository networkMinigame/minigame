package networkgame.client.lobby.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import networkgame.protocol.ClientMsg;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GameStartTest {

    private final List<Object> events = new ArrayList<>();
    private final GameStart gameStart = new GameStart(events::add, () -> events.add("경기장 준비"));

    @Test
    @DisplayName("LOAD_GAME을 받으면 경기장을 준비한 뒤 같은 로딩 번호로 완료를 보낸다")
    void sendsLoadCompleteAfterPreparingArena() {
        // when
        gameStart.load(7);

        // then
        assertThat(events).containsExactly("경기장 준비", new ClientMsg.LoadComplete(7));
    }

    @Test
    @DisplayName("로딩 중에는 움직일 수 없다")
    void cannotMoveWhileLoading() {
        // when
        gameStart.load(7);

        // then
        assertThat(gameStart.canMove()).isFalse();
    }

    @Test
    @DisplayName("START를 받으면 다시 움직일 수 있다")
    void canMoveAfterStart() {
        // given
        gameStart.load(7);

        // when
        gameStart.start();

        // then
        assertThat(gameStart.canMove()).isTrue();
    }
}
