package networkgame.client.screen.result.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;
import javax.swing.SwingUtilities;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.GameStanding;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.ServerMsg;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ResultControllerTest {
    private static final ServerMsg.ContinueRequest REQUEST = new ServerMsg.ContinueRequest(7, 15);
    private final List<ClientMsg> sent = new ArrayList<>();

    @ParameterizedTest
    @CsvSource({"계속하기,true", "로비로 돌아가기,false"})
    @DisplayName("한 번 선택하면 중복 요청이나 추가 클릭으로 표를 바꿀 수 없다")
    void sendsChoiceOnce(String choice, boolean agree) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            ResultController controller = showPrompt();

            // when
            button(controller, choice).doClick(0);
            controller.handleServerMessage(REQUEST);
            button(controller, "계속하기").doClick(0);
            button(controller, "로비로 돌아가기").doClick(0);

            // then
            assertThat(sent).containsExactly(new ClientMsg.ContinueVote(7, agree));
            assertThat(button(controller, "계속하기").isEnabled()).isFalse();
            assertThat(button(controller, "로비로 돌아가기").isEnabled()).isFalse();
        });
    }

    @Test
    @DisplayName("화면이 바뀐 뒤 도착한 클릭은 보내지 않는다")
    void ignoresLateClick() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            ResultController controller = showPrompt();
            controller.deactivate();

            // when
            button(controller, "계속하기").doClick(0);

            // then
            assertThat(sent).isEmpty();
        });
    }

    private ResultController showPrompt() {
        var result = new ServerMsg.GameResult(MiniGameType.TRAIN, List.of(new GameStanding(3, "모카", 0, 1)));
        ResultController controller = new ResultController(result, character -> null, sent::add);
        controller.handleServerMessage(REQUEST);
        return controller;
    }

    private static JButton button(ResultController controller, String text) {
        JButton button = findButton(controller.view(), text);
        assertThat(button).isNotNull();
        return button;
    }

    private static JButton findButton(Container parent, String text) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JButton button && text.equals(button.getText())) return button;
            if (child instanceof Container nested) {
                JButton found = findButton(nested, text);
                if (found != null) return found;
            }
        }
        return null;
    }
}
