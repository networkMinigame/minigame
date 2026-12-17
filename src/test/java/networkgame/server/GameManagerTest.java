package networkgame.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.List;
import java.util.Optional;
import networkgame.game.MiniGame;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.PlayerInfo;
import networkgame.protocol.ServerMsg;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GameManagerTest {
    private final GameManager manager = new GameManager();
    private final List<PlayerInfo> players = List.of(
            new PlayerInfo(3, "Dong9", 2, 836, 470, Direction.DOWN),
            new PlayerInfo(1, "박지호", 0, 956, 470, Direction.LEFT));
    private final List<Long> sessionIds = List.of(100L, 200L);

    @Test
    @DisplayName("로비에서는 진행 중인 경기를 반환하지 않는다")
    void hasNoPlayingGameInLobby() {
        // given
        GameManager manager = new GameManager();

        // when
        MiniGame playingGame = manager.playingGame();

        // then
        assertThat(playingGame).isNull();
    }

    @Test
    @DisplayName("경기 객체가 생성되어 있어도 로딩 중에는 진행 중인 경기를 반환하지 않는다")
    void hidesGameWhileLoading() {
        // given
        manager.tryStartGame(100, players, sessionIds, 0);
        MiniGame preparedGame = manager.currentGame();

        // when
        MiniGame playingGame = manager.playingGame();

        // then
        assertThat(preparedGame).isNotNull();
        assertThat(playingGame).isNull();
    }

    @Test
    @DisplayName("경기 시작 후에는 생성한 경기를 진행 중인 경기로 반환한다")
    void returnsStartedGame() {
        // given
        long loadingId =
                manager.tryStartGame(100, players, sessionIds, 0).orElseThrow().loadingId();
        manager.completeLoading(100, loadingId);
        manager.completeLoading(200, loadingId);
        manager.startLoadedGame(2_000);
        MiniGame preparedGame = manager.currentGame();

        // when
        MiniGame playingGame = manager.playingGame();

        // then
        assertThat(playingGame).isSameAs(preparedGame);
    }

    @Test
    @DisplayName("시작 요청을 승인하면 로딩 회차를 만들고 LOAD_GAME을 반환한다")
    void startsLoadingBeforePlaying() {
        // given
        long nowMillis = 0;

        // when
        Optional<ServerMsg.LoadGame> result = manager.tryStartGame(100, players, sessionIds, nowMillis);

        // then
        assertThat(result).contains(new ServerMsg.LoadGame(1));
        assertThat(manager.phase()).isEqualTo(GamePhase.LOADING);
    }

    @Test
    @DisplayName("전원 로딩 완료 후 실제 참가자 정보와 경기 시작 좌표를 반환한다")
    void createsStartingMessageAfterLoading() {
        // given
        long loadingId =
                manager.tryStartGame(100, players, sessionIds, 0).orElseThrow().loadingId();
        manager.completeLoading(100, loadingId);
        manager.completeLoading(200, loadingId);

        // when
        Optional<ServerMsg.Start> result = manager.startLoadedGame(2_000);

        // then
        assertThat(result)
                .contains(new ServerMsg.Start(List.of(
                        new GamePlayerInfo(3, "Dong9", 2, 1.5, 1.5), new GamePlayerInfo(1, "박지호", 0, 3.5, 3.5))));
        assertThat(manager.phase()).isEqualTo(GamePhase.PLAYING);
    }

    @Test
    @DisplayName("중복 시작은 새 로딩 메시지를 만들지 않고 기존 경기를 유지한다")
    void preservesCreatedMatch() {
        // given
        manager.tryStartGame(100, players, sessionIds, 0);
        MiniGame original = manager.currentGame();

        // when
        Optional<ServerMsg.LoadGame> result = manager.tryStartGame(200, players, sessionIds, 1);

        // then
        assertThat(result).isEmpty();
        assertThat(manager.currentGame()).isSameAs(original);
    }

    @Test
    @DisplayName("인원이 부족하면 경기와 로딩 메시지 없이 로비를 유지한다")
    void rejectsInsufficientPlayers() {
        // given
        List<PlayerInfo> onePlayer = List.of(players.getFirst());

        // when
        Optional<ServerMsg.LoadGame> result = manager.tryStartGame(100, onePlayer, List.of(100L), 0);

        // then
        assertThat(result).isEmpty();
        assertThat(manager.currentGame()).isNull();
        assertThat(manager.phase()).isEqualTo(GamePhase.LOBBY);
    }

    @Test
    @DisplayName("경기 생성에 실패하면 진행 단계만 LOADING으로 바뀌지 않는다")
    void preservesLobbyWhenMatchCreationFails() {
        // given
        List<PlayerInfo> duplicates = List.of(players.getFirst(), players.getFirst());

        // when
        Throwable thrown = catchThrowable(() -> manager.tryStartGame(100, duplicates, sessionIds, 0));

        // then
        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
        assertThat(manager.currentGame()).isNull();
        assertThat(manager.phase()).isEqualTo(GamePhase.LOBBY);
    }

    @Test
    @DisplayName("로딩 시간 초과 취소 시 경기 모델을 제거한다")
    void clearsMatchWhenLoadingTimesOut() {
        // given
        long loadingId =
                manager.tryStartGame(100, players, sessionIds, 0).orElseThrow().loadingId();

        // when
        Optional<ServerMsg.LoadingCancelled> result = manager.cancelLoadingIfTimedOut(10_000);

        // then
        assertThat(result).contains(new ServerMsg.LoadingCancelled(loadingId));
        assertThat(manager.currentGame()).isNull();
        assertThat(manager.phase()).isEqualTo(GamePhase.LOBBY);
    }

    @Test
    @DisplayName("로딩을 마친 참가자가 퇴장해도 경기 모델을 제거한다")
    void clearsMatchWhenReadyParticipantLeaves() {
        // given
        long loadingId =
                manager.tryStartGame(100, players, sessionIds, 0).orElseThrow().loadingId();
        manager.completeLoading(100, loadingId);

        // when
        Optional<ServerMsg.LoadingCancelled> result = manager.cancelLoadingIfParticipantLeft(100);

        // then
        assertThat(result).contains(new ServerMsg.LoadingCancelled(loadingId));
        assertThat(manager.currentGame()).isNull();
        assertThat(manager.phase()).isEqualTo(GamePhase.LOBBY);
    }

    @Test
    @DisplayName("경기가 시작된 뒤에는 로딩 시간이 지나도 경기 모델을 제거하지 않는다")
    void preservesPlayingMatchAfterLoadingDeadline() {
        // given
        long loadingId =
                manager.tryStartGame(100, players, sessionIds, 0).orElseThrow().loadingId();
        manager.completeLoading(100, loadingId);
        manager.completeLoading(200, loadingId);
        manager.startLoadedGame(2_000);
        MiniGame original = manager.currentGame();

        // when
        Optional<ServerMsg.LoadingCancelled> result = manager.cancelLoadingIfTimedOut(10_000);

        // then
        assertThat(result).isEmpty();
        assertThat(manager.currentGame()).isSameAs(original);
        assertThat(manager.phase()).isEqualTo(GamePhase.PLAYING);
    }
}
