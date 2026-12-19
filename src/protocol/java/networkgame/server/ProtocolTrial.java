package networkgame.server;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.LoadingTiming;
import networkgame.protocol.MessageCodec;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.ServerMsg;
import networkgame.server.session.SessionManager;
import networkgame.server.session.TrialSession;

/** 한 요청의 준비 메시지와 실험 메시지는 같은 방을 쓴다. 다른 요청과 방을 공유하지 않는다. */
final class ProtocolTrial implements AutoCloseable {
    record Delivery(String recipient, ServerMsg message) {}

    private final SessionManager sessions = new SessionManager();
    private final List<Peer> peers = new ArrayList<>();
    private final MiniGameType game;
    private final DispatcherLoop loop;
    private final TrialLog log;
    private long now;

    ProtocolTrial(ClientMsg input, String scenario, TrialLog log) {
        this.log = log;
        game = switch (input) {
            case ClientMsg.TrainCount ignored when !scenario.equals("dodge") -> MiniGameType.TRAIN;
            case ClientMsg.LoadComplete ignored when scenario.equals("train") -> MiniGameType.TRAIN;
            default -> MiniGameType.DODGE;
        };
        // 첫 nextInt(2)가 각각 TRAIN, DODGE를 선택하도록 재현 가능한 난수를 쓴다.
        loop = new DispatcherLoop(sessions, new Random(game == MiniGameType.TRAIN ? 0 : 4096));
    }

    List<Delivery> execute(ClientMsg input, String scenario) throws IOException, InterruptedException {
        Peer sender = prepareSender(input, scenario);
        log.clear();
        send(sender, input);
        if (input instanceof ClientMsg.GameMoveInput) {
            tick(100);
        }
        return readDeliveries(sender);
    }

    private Peer prepareSender(ClientMsg input, String scenario) throws IOException, InterruptedException {
        return switch (input) {
            case ClientMsg.Join ignored -> prepareEntry(scenario);
            case ClientMsg.Pong ignored -> join("두부");
            case ClientMsg.Chat ignored -> prepareLobby(false).host();
            case ClientMsg.Move ignored -> prepareLobby(false).host();
            case ClientMsg.Ready ignored -> {
                LobbyPair pair = prepareLobby(scenario.equals("ready"));
                yield scenario.equals("host") ? pair.host() : pair.guest();
            }
            case ClientMsg.StartRequest ignored -> {
                if (scenario.equals("solo")) yield join("두부");
                LobbyPair pair = prepareLobby(!scenario.equals("waiting"));
                yield scenario.equals("guest") ? pair.guest() : pair.host();
            }
            case ClientMsg.LoadComplete ignored -> prepareLoading(scenario);
            case ClientMsg.GameMoveInput ignored ->
                scenario.equals("lobby") ? prepareLobby(false).guest() : preparePlaying();
            case ClientMsg.TrainCount ignored -> preparePlaying();
        };
    }

    private Peer prepareEntry(String scenario) throws IOException, InterruptedException {
        switch (scenario) {
            case "occupied" -> join("두부");
            case "full" -> {
                for (String name : List.of("두부", "모찌", "나비", "치즈")) join(name);
            }
            case "started" -> prepareLoading(scenario);
            default -> {}
        }
        return connect("신규");
    }

    private record LobbyPair(Peer host, Peer guest) {}

    private LobbyPair prepareLobby(boolean ready) throws IOException, InterruptedException {
        Peer host = join("두부");
        Peer guest = join("모찌");
        if (ready) setup(guest, new ClientMsg.Ready(true));
        return new LobbyPair(host, guest);
    }

    private Peer prepareLoading(String scenario) throws IOException, InterruptedException {
        LobbyPair pair = prepareLobby(true);
        List<Delivery> events = setup(pair.host(), new ClientMsg.StartRequest());
        long started = now;
        if (!hasMessage(events, new ServerMsg.LoadGame(1, game))) {
            throw new IOException("로딩 시나리오를 시작하지 못했습니다.");
        }
        // 실제 화면의 진행 바와 튜토리얼을 가상 시계로 진행한다.
        tick(LoadingTiming.MIN_LOADING_MILLIS + LoadingTiming.TUTORIAL_DISPLAY_MILLIS);
        readDeliveries(pair.host());
        long pingTime = now;
        setup(pair.host(), new ClientMsg.Pong(pingTime));
        setup(pair.guest(), new ClientMsg.Pong(pingTime));
        setup(pair.host(), new ClientMsg.LoadComplete(1));
        if (scenario.equals("duplicate")) return pair.host();
        if (scenario.equals("timeout") || scenario.equals("before")) {
            // send에서 한 틱(1ms)을 더 진행한다. 준비 중 발생한 PING은 결과에서 제외한다.
            long deadline = started + LoadingTiming.LOADING_TIMEOUT_MILLIS;
            tick(deadline - now - (scenario.equals("timeout") ? 1 : 2));
            readDeliveries(pair.host());
        }
        return pair.guest();
    }

    private Peer preparePlaying() throws IOException, InterruptedException {
        Peer guest = prepareLoading("base");
        List<Delivery> events = setup(guest, new ClientMsg.LoadComplete(1));
        if (events.stream().noneMatch(event -> event.message() instanceof ServerMsg.Start)) {
            throw new IOException("경기가 시작되지 않았습니다.");
        }
        return guest;
    }

    private boolean hasMessage(List<Delivery> events, ServerMsg expected) {
        return events.stream().anyMatch(event -> event.message().equals(expected));
    }

    private Peer join(String name) throws IOException, InterruptedException {
        Peer peer = connect(name);
        setup(peer, new ClientMsg.Join(name, 0));
        return peer;
    }

    private Peer connect(String name) throws IOException {
        try (ServerSocket listener = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            Socket client = new Socket(listener.getInetAddress(), listener.getLocalPort());
            try {
                client.setSoTimeout(2000);
                client.setTcpNoDelay(true);
                BufferedReader reader = new BufferedReader(new InputStreamReader(client.getInputStream(), UTF_8));
                Socket server = listener.accept();
                TrialSession session = new TrialSession(server, peers.size() + 1L, sessions);
                Peer peer = new Peer(name, client, reader, session);
                peers.add(peer);
                server.setTcpNoDelay(true);
                session.start();
                return peer;
            } catch (IOException e) {
                client.close();
                throw e;
            }
        }
    }

    private List<Delivery> setup(Peer peer, ClientMsg message) throws IOException, InterruptedException {
        send(peer, message);
        return readDeliveries(peer);
    }

    private void send(Peer peer, ClientMsg message) throws IOException, InterruptedException {
        peer.socket().getOutputStream().write((MessageCodec.encode(message) + "\n").getBytes(UTF_8));
        peer.session().awaitInput();
        tick(1);
    }

    private void tick(long elapsedMillis) {
        now += elapsedMillis;
        loop.tick(now);
    }

    private List<Delivery> readDeliveries(Peer sender) throws IOException, InterruptedException {
        List<Delivery> events = new ArrayList<>();
        for (Peer peer : peers) {
            int count = peer.session().takePendingCount();
            for (int i = 0; i < count; i++) {
                String line = peer.reader().readLine();
                if (line == null) throw new IOException("응답 전에 연결이 종료됐습니다.");
                events.add(new Delivery(peer.equals(sender) ? "나" : peer.name(), MessageCodec.decodeServer(line)));
            }
        }
        log.awaitWrites(events.size());
        return events;
    }

    private record Peer(String name, Socket socket, BufferedReader reader, TrialSession session) {}

    @Override
    public void close() {
        for (Peer peer : peers) {
            peer.session().close();
            try {
                peer.socket().close();
            } catch (IOException e) {
                System.err.println(e.getMessage());
            }
        }
    }
}
