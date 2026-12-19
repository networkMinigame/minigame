package networkgame.protocol;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.JsonTypeName;
import java.util.Set;

/**
 * 클라이언트가 서버로 보내는 메시지. 한 줄에 JSON 하나로 보내고, {@code type} 필드로 어떤 record인지 구분한다.
 * 보낸 사람은 넣지 않는다. 서버 Reader가 메시지를 받은 소켓을 보고 붙인다.
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
public sealed interface ClientMsg {

    // 하위 record는 Jackson이 sealed 선언에서 찾아서 @JsonSubTypes가 필요 없다.
    // 대신 @JsonTypeName을 빠뜨리면 type이 클래스 이름(ClientMsg$Join)으로 나가므로 record마다 붙인다.

    /** 접속 직후 한 번 보낸다. {@code character}는 고른 고양이 번호. */
    @JsonTypeName("JOIN")
    record Join(String name, int character) implements ClientMsg {}

    @JsonTypeName("CHAT")
    record Chat(String text) implements ClientMsg {}

    /** 받은 {@link ServerMsg.Ping}의 {@code t}를 그대로 돌려보낸다. */
    @JsonTypeName("PONG")
    record Pong(long t) implements ClientMsg {}

    /** 로비에서 내 고양이의 위치와 바라보는 방향. */
    @JsonTypeName("MOVE")
    record Move(double x, double y, Direction direction) implements ClientMsg {}

    /** 경기에서 현재 누른 방향 전체를 보낸다. 대각선은 두 방향, 모든 키 해제는 빈 집합이다. */
    @JsonTypeName("GAME_MOVE_INPUT")
    record GameMoveInput(Set<Direction> pressedDirections) implements ClientMsg {
        public GameMoveInput {
            pressedDirections = Set.copyOf(pressedDirections);
        }
    }

    @JsonTypeName("TRAIN_COUNT")
    record TrainCount(int count) implements ClientMsg {}

    /** MVP에서 입장자가 즉시 게임 시작을 요청한다. */
    @JsonTypeName("START_REQUEST")
    record StartRequest() implements ClientMsg {}

    /** 결과 화면에서 이번 경기의 진행 동의 요청에 한 번 응답한다. */
    @JsonTypeName("CONTINUE_VOTE")
    record ContinueVote(long loadingId, boolean agree) implements ClientMsg {}

    @JsonTypeName("READY")
    record Ready(boolean ready) implements ClientMsg {}

    /** 받은 LOAD_GAME의 loadingId로 로딩을 마쳤다고 알린다. */
    @JsonTypeName("LOAD_COMPLETE")
    record LoadComplete(long loadingId) implements ClientMsg {}
}
