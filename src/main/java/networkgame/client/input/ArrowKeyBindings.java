package networkgame.client.input;

import java.awt.KeyEventDispatcher;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import networkgame.protocol.Direction;

/** 방향키의 누름·뗌 동작을 등록하고, 키 이벤트에 맞춰 눌린 방향 목록을 갱신한다. EDT에서만 쓴다. */
final class ArrowKeyBindings implements KeyEventDispatcher {
    private static final Map<Integer, Direction> DIRECTIONS = Map.of(
            KeyEvent.VK_UP, Direction.UP,
            KeyEvent.VK_DOWN, Direction.DOWN,
            KeyEvent.VK_LEFT, Direction.LEFT,
            KeyEvent.VK_RIGHT, Direction.RIGHT);

    private final Set<Direction> pressed;
    private final List<Direction> presses = new ArrayList<>();

    ArrowKeyBindings(Set<Direction> pressed) {
        this.pressed = pressed;
    }

    List<Direction> takePresses() {
        if (presses.isEmpty()) return List.of();
        List<Direction> result = List.copyOf(presses);
        presses.clear();
        return result;
    }

    void clear() {
        pressed.clear();
        presses.clear();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        // 누름과 뗌 사이에 Shift·Ctrl 상태가 달라져도 같은 키로 처리한다.
        Direction direction = DIRECTIONS.get(event.getKeyCode());
        if (direction == null) {
            return false;
        }
        switch (event.getID()) {
            case KeyEvent.KEY_PRESSED -> {
                if (pressed.add(direction)) presses.add(direction);
            }
            case KeyEvent.KEY_RELEASED -> pressed.remove(direction);
            default -> {
                return false;
            }
        }
        return true;
    }
}
