package networkgame.server;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.MessageCodec;
import networkgame.protocol.ServerMsg;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** 브라우저와 같은 컴퓨터에서만 여는 개발용 문서 서버. */
public final class ProtocolDocs {
    private static final String ADDRESS = "127.0.0.1";
    private static final int PORT = Integer.parseInt(System.getenv().getOrDefault("PROTOCOL_PORT", "8787"));
    private static final String HOST = ADDRESS + ":" + PORT;
    private static final int MAX_BYTES = 32 * 1024;
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final byte[] CATALOG = JSON.writeValueAsBytes(ProtocolCatalog.entries());
    private static final Semaphore SLOTS = new Semaphore(4);

    public static void main(String[] args) throws IOException {
        TrialLog.install();
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.ofLiteral(ADDRESS), PORT), 16);
        server.createContext("/", ProtocolDocs::handle);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.start();
        System.out.println("Protocol Reference  http://" + HOST);
    }

    private static void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            if (!HOST.equals(exchange.getRequestHeaders().getFirst("Host"))) {
                error(exchange, 403, "로컬 주소에서 열어 주세요.");
                return;
            }
            String path = exchange.getRequestURI().getPath();
            switch (exchange.getRequestMethod()) {
                case "GET" -> serve(exchange, path);
                case "POST" -> run(exchange, path);
                default -> error(exchange, 405, "지원하지 않는 요청입니다.");
            }
        }
    }

    private static void serve(HttpExchange exchange, String path) throws IOException {
        Path web = Path.of("src/protocol/web");
        switch (path) {
            case "/" -> respond(exchange, 200, "text/html", Files.readAllBytes(web.resolve("index.html")));
            case "/app.js", "/guide.js", "/diagrams.js" ->
                respond(exchange, 200, "text/javascript", Files.readAllBytes(web.resolve(path.substring(1))));
            case "/style.css" -> respond(exchange, 200, "text/css", Files.readAllBytes(web.resolve("style.css")));
            case "/cat.png" ->
                respond(
                        exchange,
                        200,
                        "image/png",
                        Files.readAllBytes(
                                Path.of("resources/characters/round-cats/player1/player1_idle_down_01.png")));
            case "/api/catalog" -> respond(exchange, 200, "application/json", CATALOG);
            default -> error(exchange, 404, "존재하지 않는 경로입니다.");
        }
    }

    private static void run(HttpExchange exchange, String path) throws IOException {
        var headers = exchange.getRequestHeaders();
        if (!path.matches("/api/run/[CS]/[A-Z_]+/[a-z]+")
                || !("http://" + HOST).equals(headers.getFirst("Origin"))
                || !"application/json".equals(headers.getFirst("Content-Type"))) {
            error(exchange, 403, "문서 화면에서 실행해 주세요.");
            return;
        }
        byte[] body = exchange.getRequestBody().readNBytes(MAX_BYTES + 1);
        if (body.length > MAX_BYTES) {
            error(exchange, 413, "입력은 32 KiB까지 가능합니다.");
            return;
        }
        if (!SLOTS.tryAcquire()) {
            error(exchange, 429, "실행 중인 방이 많습니다. 잠시 후 다시 시도해 주세요.");
            return;
        }
        Object result;
        try {
            String[] parts = path.split("/", -1);
            result = execute(parts[3], parts[4], parts[5], new String(body, UTF_8));
        } catch (JacksonException e) {
            error(exchange, 422, e.getOriginalMessage());
            return;
        } catch (IllegalArgumentException e) {
            error(exchange, 422, e.getMessage());
            return;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            error(exchange, 503, "실행이 중단됐습니다.");
            return;
        } catch (IOException | RuntimeException e) {
            e.printStackTrace();
            error(exchange, 500, "로컬 방을 실행하지 못했습니다. 콘솔을 확인해 주세요.");
            return;
        } finally {
            SLOTS.release();
        }
        respond(exchange, 200, "application/json", JSON.writeValueAsBytes(result));
    }

    private static Object execute(String side, String type, String scenario, String input)
            throws IOException, InterruptedException {
        if ("S".equals(side)) {
            ServerMsg message = MessageCodec.decodeServer(input);
            requireType(message, type);
            return Map.of("decoded", JSON.readTree(MessageCodec.encode(message)));
        }
        ClientMsg message = MessageCodec.decodeClient(input);
        requireType(message, type);
        try (TrialLog log = new TrialLog();
                ProtocolTrial trial = new ProtocolTrial(message, scenario, log)) {
            var events = trial.execute(message, scenario);
            return Map.of(
                    "events", events, "logs", log.snapshot(), "sent", JSON.readTree(MessageCodec.encode(message)));
        }
    }

    private static void requireType(Object message, String type) {
        if (!ProtocolCatalog.nameOf(message.getClass()).equals(type)) {
            throw new IllegalArgumentException("선택한 메시지의 type은 " + type + "입니다.");
        }
    }

    private static void error(HttpExchange exchange, int status, String reason) throws IOException {
        respond(exchange, status, "application/json", JSON.writeValueAsBytes(Map.of("error", reason)));
    }

    private static void respond(HttpExchange exchange, int status, String mime, byte[] bytes) throws IOException {
        var headers = exchange.getResponseHeaders();
        headers.set("Content-Type", mime + "; charset=utf-8");
        headers.set("Cache-Control", "no-store");
        headers.set("Content-Security-Policy", "default-src 'self'; frame-ancestors 'none'; base-uri 'none'");
        headers.set("X-Content-Type-Options", "nosniff");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }
}
