package networkgame.client.result.controller;

import java.awt.image.BufferedImage;
import java.util.Set;
import java.util.function.IntFunction;
import javax.swing.JComponent;
import networkgame.client.controller.ScreenController;
import networkgame.client.result.model.ResultEntry;
import networkgame.client.result.view.ResultView;
import networkgame.protocol.Direction;
import networkgame.protocol.GameStanding;
import networkgame.protocol.ServerMsg;

/** 수신한 순위로 공통 단상 화면을 구성한다. 화면 전환은 ScreenRouter가 맡는다. */
public final class ResultController implements ScreenController {
    private final ResultView view;

    public ResultController(ServerMsg.GameResult result, IntFunction<BufferedImage> catSprite) {
        view = new ResultView(
                result.standings().stream()
                        .map(ResultController::toResultEntry)
                        .toList(),
                catSprite);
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
    public void handleServerMessage(ServerMsg serverMsg) {}

    @Override
    public void updateFrame(Set<Direction> pressed) {}
}
