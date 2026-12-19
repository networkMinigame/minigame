package networkgame.server;

import com.fasterxml.jackson.annotation.JsonTypeName;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import networkgame.protocol.*;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 필드와 열거형은 실제 메시지 선언에서 읽고, 예제는 게임과 같은 코덱으로 왕복 검사한다. */
final class ProtocolCatalog {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    record Entry(String key, List<Field> fields, JsonNode example) {}

    record Field(String name, String type, List<String> values, List<Field> children) {}

    static List<Entry> entries() {
        List<Entry> entries = new ArrayList<>();
        for (ClientMsg sample : clientExamples()) {
            String line = MessageCodec.encode(sample);
            if (!sample.equals(MessageCodec.decodeClient(line))) throw new IllegalStateException(line);
            entries.add(entry("C", sample.getClass(), line));
        }
        for (ServerMsg sample : serverExamples()) {
            String line = MessageCodec.encode(sample);
            if (!sample.equals(MessageCodec.decodeServer(line))) throw new IllegalStateException(line);
            entries.add(entry("S", sample.getClass(), line));
        }
        checkCoverage(entries, "C", ClientMsg.class);
        checkCoverage(entries, "S", ServerMsg.class);
        return entries;
    }

    private static Entry entry(String side, Class<?> type, String line) {
        return new Entry(side + "/" + nameOf(type), fields(type), JSON.readTree(line));
    }

    static String nameOf(Class<?> type) {
        return type.getAnnotation(JsonTypeName.class).value();
    }

    private static void checkCoverage(List<Entry> entries, String side, Class<?> base) {
        for (Class<?> type : base.getPermittedSubclasses()) {
            String key = side + "/" + nameOf(type);
            if (entries.stream().filter(entry -> entry.key().equals(key)).count() != 1) {
                throw new IllegalStateException("메시지별로 예제 하나가 필요합니다. " + key);
            }
        }
    }

    private static List<Field> fields(Class<?> type) {
        return Arrays.stream(type.getRecordComponents())
                .map(ProtocolCatalog::field)
                .toList();
    }

    private static Field field(RecordComponent component) {
        Class<?> type = component.getType();
        String label = type.getSimpleName();
        if (component.getGenericType() instanceof ParameterizedType container) {
            type = (Class<?>) container.getActualTypeArguments()[0];
            label += "<" + type.getSimpleName() + ">";
        }
        List<String> values = type.isEnum()
                ? Arrays.stream(type.getEnumConstants()).map(Object::toString).toList()
                : List.of();
        return new Field(component.getName(), label, values, type.isRecord() ? fields(type) : List.of());
    }

    private static List<ClientMsg> clientExamples() {
        return List.of(
                new ClientMsg.Join("나비", 0),
                new ClientMsg.Move(920, 480, Direction.RIGHT),
                new ClientMsg.Ready(true),
                new ClientMsg.StartRequest(),
                new ClientMsg.LoadComplete(1),
                new ClientMsg.GameMoveInput(Set.of(Direction.RIGHT)),
                new ClientMsg.TrainCount(12),
                new ClientMsg.Pong(3000),
                new ClientMsg.Chat("안녕!"));
    }

    private static List<ServerMsg> serverExamples() {
        PlayerInfo host = new PlayerInfo(0, "나비", 0, 836, 470, Direction.DOWN);
        PlayerInfo guest = new PlayerInfo(1, "모찌", 1, 956, 470, Direction.DOWN);
        PassengerState passenger = new PassengerState(0, 1, 694.48, 579.36, 579.36, Direction.RIGHT);
        return List.of(
                new ServerMsg.Welcome(0, List.of(host)),
                new ServerMsg.Reject(RejectReason.NAME_TAKEN),
                new ServerMsg.Joined(guest),
                new ServerMsg.Left(1),
                new ServerMsg.Moved(1, 920, 480, Direction.RIGHT),
                new ServerMsg.ReadyState(0, List.of(0, 1)),
                new ServerMsg.LoadGame(1, MiniGameType.DODGE),
                new ServerMsg.LoadingCancelled(1),
                new ServerMsg.Start(
                        List.of(new GamePlayerInfo(0, "나비", 0, 1.5, 1.5), new GamePlayerInfo(1, "모찌", 1, 3.5, 3.5))),
                new ServerMsg.GameMoveState(List.of(
                        new GamePlayerState(0, 1.5, 1.5, Direction.DOWN, 3, false),
                        new GamePlayerState(1, 3.7, 3.5, Direction.RIGHT, 3, false))),
                new ServerMsg.DogWaveState(List.of(
                        new DogState(0, Direction.RIGHT, 4, DogState.Phase.WARNING, 0, 4.5),
                        new DogState(1, Direction.RIGHT, 2, DogState.Phase.WARNING, 0, 2.5),
                        new DogState(2, Direction.RIGHT, 3, DogState.Phase.WARNING, 0, 3.5))),
                new ServerMsg.TrainPassengers(List.of(new PlayerPassengers(0, List.of(passenger)))),
                new ServerMsg.GameResult(
                        MiniGameType.TRAIN, List.of(new GameStanding(0, "나비", 0, 1), new GameStanding(1, "모찌", 1, 2))),
                new ServerMsg.LobbyReturned(List.of(host, guest)),
                new ServerMsg.Ping(3000),
                new ServerMsg.Chat(0, "안녕!"));
    }
}
