package networkgame.protocol;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.JsonTypeName;
import java.util.List;

/**
 * 서버가 클라이언트로 보내는 메시지. 형식은 {@link ClientMsg}와 같다.
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
public sealed interface ServerMsg {

    /** 현재 보이는 모든 강아지다. 이전 목록에만 있는 ID는 화면에서 제거한다. */
    @JsonTypeName("DOG_WAVE_STATE")
    record DogWaveState(List<DogState> dogs) implements ServerMsg {
        public DogWaveState {
            dogs = List.copyOf(dogs);
        }
    }

    /** JOIN한 본인에게만 보낸다. {@code id}는 받는 사람의 playerId, {@code players}는 본인을 포함한 현재 접속자. */
    @JsonTypeName("WELCOME")
    record Welcome(int id, List<PlayerInfo> players) implements ServerMsg {
        // 같은 메시지 객체를 여러 sendQueue에 넣으면 Writer 스레드들이 같이 읽는다. 바뀌지 않는 목록으로 복사해 둔다.
        public Welcome {
            players = List.copyOf(players);
        }
    }

    /** 입장 거절. 보낸 뒤 서버가 연결을 닫는다. */
    @JsonTypeName("REJECT")
    record Reject(RejectReason reason) implements ServerMsg {}

    /** 새로 들어온 사람을 기존 접속자에게 알린다. */
    @JsonTypeName("JOINED")
    record Joined(PlayerInfo player) implements ServerMsg {}

    @JsonTypeName("LEFT")
    record Left(int id) implements ServerMsg {}

    /** {@code from}은 보낸 사람의 playerId. 서버가 채운다. */
    @JsonTypeName("CHAT")
    record Chat(int from, String text) implements ServerMsg {}

    /** {@code t}는 서버가 보낸 시각. 클라이언트는 해석하지 않고 {@link ClientMsg.Pong}으로 그대로 돌려준다. */
    @JsonTypeName("PING")
    record Ping(long t) implements ServerMsg {}

    /** 다른 사람의 로비 위치와 바라보는 방향. */
    @JsonTypeName("MOVED")
    record Moved(int id, double x, double y, Direction direction) implements ServerMsg {}

    /** 본인을 포함한 경기 참가자의 서버 기준 위치와 방향 목록이다. */
    @JsonTypeName("GAME_MOVE_STATE")
    record GameMoveState(List<GamePlayerState> players) implements ServerMsg {
        public GameMoveState {
            players = List.copyOf(players);
        }
    }

    /** 경기가 끝나면 시작 명단 전체의 순위를 연결된 경기 참가자에게 보낸다. */
    @JsonTypeName("GAME_RESULT")
    record GameResult(MiniGameType gameType, List<GameStanding> standings) implements ServerMsg {
        public GameResult {
            standings = List.copyOf(standings);
        }
    }

    /** 이탈이 있었던 경기의 결과 표시 후 남은 참가자에게 다음 경기 진행 여부를 묻는다. */
    @JsonTypeName("CONTINUE_REQUEST")
    record ContinueRequest(long loadingId, int timeoutSeconds) implements ServerMsg {}

    /** 결과 표시가 끝나면 현재 로비 참가자 명단과 함께 로비 복귀를 알린다. */
    @JsonTypeName("LOBBY_RETURNED")
    record LobbyReturned(List<PlayerInfo> players) implements ServerMsg {
        public LobbyReturned {
            players = List.copyOf(players);
        }
    }

    /**
     * 로비의 방장과 준비 상태. 입장·퇴장·준비 변경 때 로비 전원에게 보낸다.
     * {@code readyIds}는 입장 순서이고, 늘 준비한 것으로 보는 방장도 들어 있다.
     */
    @JsonTypeName("READY_STATE")
    record ReadyState(int hostId, List<Integer> readyIds) implements ServerMsg {
        public ReadyState {
            readyIds = List.copyOf(readyIds);
        }
    }

    /**
     * 참가자에게 {@code gameType} 경기 화면 로딩을 지시한다. 로딩을 마치면 같은 loadingId로 LOAD_COMPLETE를 보낸다.
     */
    @JsonTypeName("LOAD_GAME")
    record LoadGame(long loadingId, MiniGameType gameType) implements ServerMsg {}

    /** 로딩 중 퇴장이나 시간 초과로 이번 경기를 취소한다. 받은 클라이언트는 로비로 돌아간다. */
    @JsonTypeName("LOADING_CANCELLED")
    record LoadingCancelled(long loadingId) implements ServerMsg {}

    /** 열차 경기 START 바로 다음에 한 번 보낸다. 참가자마다 승객 배치가 달라서 참가자별 목록을 START 순서로 담는다. */
    @JsonTypeName("TRAIN_PASSENGERS")
    record TrainPassengers(List<PlayerPassengers> players) implements ServerMsg {
        public TrainPassengers {
            players = List.copyOf(players);
        }
    }

    /** 전원 준비가 끝나 게임을 시작한다. */
    @JsonTypeName("START")
    record Start(List<GamePlayerInfo> players) implements ServerMsg {
        public Start {
            players = List.copyOf(players);
        }
    }
}
