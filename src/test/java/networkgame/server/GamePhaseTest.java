package networkgame.server;

import static org.assertj.core.api.Assertions.assertThat;

import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GamePhaseTest {
    @Test
    @DisplayName("LOBBY 단계에서 입장 요청을 허용한다")
    void lobbyJoin() {
        // given
        ClientMsg message = new ClientMsg.Join("모카", 0);

        // when
        boolean accepted = GamePhase.LOBBY.acceptsClientMessage(message);

        // then
        assertThat(accepted).isTrue();
    }

    @Test
    @DisplayName("LOBBY 단계에서 연결 응답 요청을 허용한다")
    void lobbyPong() {
        // given
        ClientMsg message = new ClientMsg.Pong(0);

        // when
        boolean accepted = GamePhase.LOBBY.acceptsClientMessage(message);

        // then
        assertThat(accepted).isTrue();
    }

    @Test
    @DisplayName("LOBBY 단계에서 이동 요청을 허용한다")
    void lobbyMove() {
        // given
        ClientMsg message = new ClientMsg.Move(100, 200, Direction.DOWN);

        // when
        boolean accepted = GamePhase.LOBBY.acceptsClientMessage(message);

        // then
        assertThat(accepted).isTrue();
    }

    @Test
    @DisplayName("LOBBY 단계에서 시작 요청을 허용한다")
    void lobbyStart() {
        // given
        ClientMsg message = new ClientMsg.StartRequest();

        // when
        boolean accepted = GamePhase.LOBBY.acceptsClientMessage(message);

        // then
        assertThat(accepted).isTrue();
    }

    @Test
    @DisplayName("LOBBY 단계에서 준비 요청을 무시한다")
    void lobbyReady() {
        // given
        ClientMsg message = new ClientMsg.Ready(true);

        // when
        boolean accepted = GamePhase.LOBBY.acceptsClientMessage(message);

        // then
        assertThat(accepted).isFalse();
    }

    @Test
    @DisplayName("LOBBY 단계에서 채팅 요청을 무시한다")
    void lobbyChat() {
        // given
        ClientMsg message = new ClientMsg.Chat("안녕");

        // when
        boolean accepted = GamePhase.LOBBY.acceptsClientMessage(message);

        // then
        assertThat(accepted).isFalse();
    }

    @Test
    @DisplayName("PLAYING 단계에서 입장 요청을 무시한다")
    void playingJoin() {
        // given
        ClientMsg message = new ClientMsg.Join("모카", 0);

        // when
        boolean accepted = GamePhase.PLAYING.acceptsClientMessage(message);

        // then
        assertThat(accepted).isFalse();
    }

    @Test
    @DisplayName("PLAYING 단계에서 연결 응답 요청을 허용한다")
    void playingPong() {
        // given
        ClientMsg message = new ClientMsg.Pong(0);

        // when
        boolean accepted = GamePhase.PLAYING.acceptsClientMessage(message);

        // then
        assertThat(accepted).isTrue();
    }

    @Test
    @DisplayName("PLAYING 단계에서 이동 요청을 허용한다")
    void playingMove() {
        // given
        ClientMsg message = new ClientMsg.Move(100, 200, Direction.DOWN);

        // when
        boolean accepted = GamePhase.PLAYING.acceptsClientMessage(message);

        // then
        assertThat(accepted).isTrue();
    }

    @Test
    @DisplayName("PLAYING 단계에서 시작 요청을 무시한다")
    void playingStart() {
        // given
        ClientMsg message = new ClientMsg.StartRequest();

        // when
        boolean accepted = GamePhase.PLAYING.acceptsClientMessage(message);

        // then
        assertThat(accepted).isFalse();
    }

    @Test
    @DisplayName("PLAYING 단계에서 준비 요청을 무시한다")
    void playingReady() {
        // given
        ClientMsg message = new ClientMsg.Ready(true);

        // when
        boolean accepted = GamePhase.PLAYING.acceptsClientMessage(message);

        // then
        assertThat(accepted).isFalse();
    }

    @Test
    @DisplayName("PLAYING 단계에서 채팅 요청을 무시한다")
    void playingChat() {
        // given
        ClientMsg message = new ClientMsg.Chat("안녕");

        // when
        boolean accepted = GamePhase.PLAYING.acceptsClientMessage(message);

        // then
        assertThat(accepted).isFalse();
    }

    @Test
    @DisplayName("RESULT 단계에서 입장 요청을 무시한다")
    void resultJoin() {
        // given
        ClientMsg message = new ClientMsg.Join("모카", 0);

        // when
        boolean accepted = GamePhase.RESULT.acceptsClientMessage(message);

        // then
        assertThat(accepted).isFalse();
    }

    @Test
    @DisplayName("RESULT 단계에서 연결 응답 요청을 허용한다")
    void resultPong() {
        // given
        ClientMsg message = new ClientMsg.Pong(0);

        // when
        boolean accepted = GamePhase.RESULT.acceptsClientMessage(message);

        // then
        assertThat(accepted).isTrue();
    }

    @Test
    @DisplayName("RESULT 단계에서 이동 요청을 무시한다")
    void resultMove() {
        // given
        ClientMsg message = new ClientMsg.Move(100, 200, Direction.DOWN);

        // when
        boolean accepted = GamePhase.RESULT.acceptsClientMessage(message);

        // then
        assertThat(accepted).isFalse();
    }

    @Test
    @DisplayName("RESULT 단계에서 시작 요청을 무시한다")
    void resultStart() {
        // given
        ClientMsg message = new ClientMsg.StartRequest();

        // when
        boolean accepted = GamePhase.RESULT.acceptsClientMessage(message);

        // then
        assertThat(accepted).isFalse();
    }

    @Test
    @DisplayName("RESULT 단계에서 준비 요청을 무시한다")
    void resultReady() {
        // given
        ClientMsg message = new ClientMsg.Ready(true);

        // when
        boolean accepted = GamePhase.RESULT.acceptsClientMessage(message);

        // then
        assertThat(accepted).isFalse();
    }

    @Test
    @DisplayName("RESULT 단계에서 채팅 요청을 무시한다")
    void resultChat() {
        // given
        ClientMsg message = new ClientMsg.Chat("안녕");

        // when
        boolean accepted = GamePhase.RESULT.acceptsClientMessage(message);

        // then
        assertThat(accepted).isFalse();
    }

    @Test
    @DisplayName("LOADING 단계에서 입장 요청을 무시한다")
    void loadingJoin() {
        // given
        ClientMsg message = new ClientMsg.Join("모카", 0);

        // when
        boolean accepted = GamePhase.LOADING.acceptsClientMessage(message);

        // then
        assertThat(accepted).isFalse();
    }

    @Test
    @DisplayName("LOADING 단계에서 연결 응답 요청을 허용한다")
    void loadingPong() {
        // given
        ClientMsg message = new ClientMsg.Pong(0);

        // when
        boolean accepted = GamePhase.LOADING.acceptsClientMessage(message);

        // then
        assertThat(accepted).isTrue();
    }

    @Test
    @DisplayName("LOADING 단계에서 이동 요청을 무시한다")
    void loadingMove() {
        // given
        ClientMsg message = new ClientMsg.Move(100, 200, Direction.DOWN);

        // when
        boolean accepted = GamePhase.LOADING.acceptsClientMessage(message);

        // then
        assertThat(accepted).isFalse();
    }

    @Test
    @DisplayName("LOADING 단계에서 시작 요청을 무시한다")
    void loadingStart() {
        // given
        ClientMsg message = new ClientMsg.StartRequest();

        // when
        boolean accepted = GamePhase.LOADING.acceptsClientMessage(message);

        // then
        assertThat(accepted).isFalse();
    }

    @Test
    @DisplayName("LOBBY 단계에서 로딩 완료 요청을 무시한다")
    void lobbyLoadComplete() {
        // given
        ClientMsg message = new ClientMsg.LoadComplete(1L);

        // when
        boolean accepted = GamePhase.LOBBY.acceptsClientMessage(message);

        // then
        assertThat(accepted).isFalse();
    }

    @Test
    @DisplayName("LOADING 단계에서 로딩 완료 요청을 허용한다")
    void loadingLoadComplete() {
        // given
        ClientMsg message = new ClientMsg.LoadComplete(1L);

        // when
        boolean accepted = GamePhase.LOADING.acceptsClientMessage(message);

        // then
        assertThat(accepted).isTrue();
    }

    @Test
    @DisplayName("PLAYING 단계에서 로딩 완료 요청을 무시한다")
    void playingLoadComplete() {
        // given
        ClientMsg message = new ClientMsg.LoadComplete(1L);

        // when
        boolean accepted = GamePhase.PLAYING.acceptsClientMessage(message);

        // then
        assertThat(accepted).isFalse();
    }
}
