package networkgame.client.controller;

import java.util.Set;
import networkgame.protocol.Direction;
import networkgame.protocol.RejectReason;

/** ScreenRouter가 화면을 띄우고 닫을 때 쓰는 창 기능. 모든 메서드는 EDT에서 호출한다. */
public interface ScreenWindow {
    /** 첫 화면으로 창을 띄운다. 창이 닫히면 {@code onClosed}를 부른다. */
    void open(ScreenController firstScreen, Runnable onClosed);

    void showScreen(ScreenController screen);

    void updateTitle(String title);

    Set<Direction> pressedKeys();

    /** 창이 닫혔거나 닫히는 중이면 true. */
    boolean isClosing();

    void closeOnReject(RejectReason reason);

    void closeOnConnectionLost();
}
