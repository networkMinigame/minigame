package networkgame.client.screen.result.controller;

import java.awt.BorderLayout;
import java.awt.image.BufferedImage;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import javax.swing.JComponent;
import javax.swing.JPanel;
import networkgame.client.controller.ScreenController;
import networkgame.client.screen.result.model.ResultEntry;
import networkgame.client.screen.result.view.ContinuePanel;
import networkgame.client.screen.result.view.ResultView;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.GameStanding;
import networkgame.protocol.ServerMsg;

/** 수신한 순위로 공통 단상 화면을 구성한다. 화면 전환은 ScreenRouter가 맡는다. */
public final class ResultController implements ScreenController {
    private final JPanel view = new JPanel(new BorderLayout());
    private final Consumer<ClientMsg> send;
    private ContinuePanel prompt;
    private long requestedAt;
    private ServerMsg.ContinueRequest request;
    private boolean acceptingVotes;

    public ResultController(
            ServerMsg.GameResult result, IntFunction<BufferedImage> catSprite, Consumer<ClientMsg> send) {
        this.send = send;
        view.add(
                new ResultView(
                        result.standings().stream()
                                .map(ResultController::toResultEntry)
                                .toList(),
                        catSprite),
                BorderLayout.CENTER);
    }

    private static ResultEntry toResultEntry(GameStanding standing) {
        return new ResultEntry(standing.name(), standing.character(), standing.rank());
    }

    @Override
    public JComponent view() {
        return view;
    }

    @Override
    public String windowTitle() {
        return "미니게임 · 경기 결과";
    }

    @Override
    public void handleServerMessage(ServerMsg serverMsg) {
        if (!(serverMsg instanceof ServerMsg.ContinueRequest incoming) || request != null) return;
        request = incoming;
        requestedAt = System.nanoTime();
        acceptingVotes = true;
        prompt = new ContinuePanel(() -> vote(true), () -> vote(false));
        prompt.showRemaining(request.timeoutSeconds());
        view.add(prompt, BorderLayout.SOUTH);
        view.revalidate();
        view.repaint();
    }

    private void vote(boolean agree) {
        if (!acceptingVotes) return;
        acceptingVotes = false;
        prompt.showWaiting(agree ? "다른 참가자의 응답을 기다리고 있습니다." : "로비로 돌아갑니다.");
        send.accept(new ClientMsg.ContinueVote(request.loadingId(), agree));
    }

    @Override
    public void updateFrame(Set<Direction> pressed) {
        if (prompt == null) return;
        long elapsed = TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - requestedAt);
        long remaining = Math.max(0, request.timeoutSeconds() - elapsed);
        prompt.showRemaining(remaining);
        if (remaining == 0 && acceptingVotes) {
            acceptingVotes = false;
            prompt.showWaiting("응답 시간이 끝났습니다.");
        }
    }

    @Override
    public void deactivate() {
        acceptingVotes = false;
    }
}
