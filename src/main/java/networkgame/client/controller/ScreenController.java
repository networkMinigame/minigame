package networkgame.client.controller;

import java.util.List;
import java.util.Set;
import javax.swing.JComponent;
import networkgame.protocol.Direction;
import networkgame.protocol.ServerMsg;

/** 화면 상태와 UI는 EDT에서만 다룬다. */
public interface ScreenController {
    JComponent view();

    String windowTitle();

    void handleServerMessage(ServerMsg serverMsg);

    default void onKeyPresses(List<Direction> presses) {}

    void updateFrame(Set<Direction> pressed);

    default void sendPendingInput(Set<Direction> pressed) {}

    /** 화면 교체나 연결 종료 시 입력을 비활성화한다. 같은 화면에 여러 번 호출될 수 있다. */
    default void deactivate() {}
}
