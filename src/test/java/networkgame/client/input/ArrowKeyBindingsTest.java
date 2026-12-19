package networkgame.client.input;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import javax.swing.JPanel;
import networkgame.protocol.Direction;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ArrowKeyBindingsTest {
    @Test
    @DisplayName("네 방향키를 누르면 각각의 방향이 눌린 상태가 된다")
    void pressesAllDirections() {
        // given
        JPanel source = new JPanel();
        Set<Direction> pressed = EnumSet.noneOf(Direction.class);
        ArrowKeyBindings bindings = new ArrowKeyBindings(pressed);
        int[] keyCodes = {KeyEvent.VK_UP, KeyEvent.VK_DOWN, KeyEvent.VK_LEFT, KeyEvent.VK_RIGHT};

        // when
        for (int keyCode : keyCodes) {
            bindings.dispatchKeyEvent(
                    new KeyEvent(source, KeyEvent.KEY_PRESSED, 0, 0, keyCode, KeyEvent.CHAR_UNDEFINED));
        }

        // then
        assertThat(pressed).containsExactlyInAnyOrder(Direction.UP, Direction.DOWN, Direction.LEFT, Direction.RIGHT);
    }

    @Test
    @DisplayName("눌린 네 방향키를 모두 놓으면 눌린 방향이 남지 않는다")
    void releasesAllDirections() {
        // given
        JPanel source = new JPanel();
        Set<Direction> pressed = EnumSet.allOf(Direction.class);
        ArrowKeyBindings bindings = new ArrowKeyBindings(pressed);
        int[] keyCodes = {KeyEvent.VK_UP, KeyEvent.VK_DOWN, KeyEvent.VK_LEFT, KeyEvent.VK_RIGHT};

        // when
        for (int keyCode : keyCodes) {
            bindings.dispatchKeyEvent(
                    new KeyEvent(source, KeyEvent.KEY_RELEASED, 0, 0, keyCode, KeyEvent.CHAR_UNDEFINED));
        }

        // then
        assertThat(pressed).isEmpty();
    }

    @Test
    @DisplayName("방향키를 누르면 그 방향이 눌린 상태가 된다")
    void pressesDirection() {
        // given
        JPanel source = new JPanel();
        Set<Direction> pressed = EnumSet.noneOf(Direction.class);
        ArrowKeyBindings bindings = new ArrowKeyBindings(pressed);
        KeyEvent press = new KeyEvent(source, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_RIGHT, KeyEvent.CHAR_UNDEFINED);

        // when
        boolean handled = bindings.dispatchKeyEvent(press);

        // then
        assertThat(handled).isTrue();
        assertThat(pressed).containsExactly(Direction.RIGHT);
    }

    @Test
    @DisplayName("오른쪽·위 방향키를 누른 채 오른쪽 방향키를 놓으면 오른쪽 이동만 멈춘다")
    void releasesDirectionWithoutModifiers() {
        // given
        JPanel source = new JPanel();
        Set<Direction> pressed = EnumSet.noneOf(Direction.class);
        ArrowKeyBindings bindings = new ArrowKeyBindings(pressed);
        bindings.dispatchKeyEvent(
                new KeyEvent(source, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_RIGHT, KeyEvent.CHAR_UNDEFINED));
        bindings.dispatchKeyEvent(
                new KeyEvent(source, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_UP, KeyEvent.CHAR_UNDEFINED));
        KeyEvent release =
                new KeyEvent(source, KeyEvent.KEY_RELEASED, 1, 0, KeyEvent.VK_RIGHT, KeyEvent.CHAR_UNDEFINED);

        // when
        boolean handled = bindings.dispatchKeyEvent(release);

        // then
        assertThat(handled).isTrue();
        assertThat(pressed).containsExactly(Direction.UP);
    }

    @Test
    @DisplayName("Shift를 누른 채 오른쪽 방향키를 놓아도 오른쪽 이동만 멈춘다")
    void releasesDirectionWithShift() {
        // given
        JPanel source = new JPanel();
        Set<Direction> pressed = EnumSet.noneOf(Direction.class);
        ArrowKeyBindings bindings = new ArrowKeyBindings(pressed);
        bindings.dispatchKeyEvent(
                new KeyEvent(source, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_RIGHT, KeyEvent.CHAR_UNDEFINED));
        bindings.dispatchKeyEvent(
                new KeyEvent(source, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_UP, KeyEvent.CHAR_UNDEFINED));
        KeyEvent release = new KeyEvent(
                source,
                KeyEvent.KEY_RELEASED,
                1,
                InputEvent.SHIFT_DOWN_MASK,
                KeyEvent.VK_RIGHT,
                KeyEvent.CHAR_UNDEFINED);

        // when
        boolean handled = bindings.dispatchKeyEvent(release);

        // then
        assertThat(handled).isTrue();
        assertThat(pressed).containsExactly(Direction.UP);
    }

    @Test
    @DisplayName("Ctrl을 누른 채 오른쪽 방향키를 놓아도 오른쪽 이동만 멈춘다")
    void releasesDirectionWithCtrl() {
        // given
        JPanel source = new JPanel();
        Set<Direction> pressed = EnumSet.noneOf(Direction.class);
        ArrowKeyBindings bindings = new ArrowKeyBindings(pressed);
        bindings.dispatchKeyEvent(
                new KeyEvent(source, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_RIGHT, KeyEvent.CHAR_UNDEFINED));
        bindings.dispatchKeyEvent(
                new KeyEvent(source, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_UP, KeyEvent.CHAR_UNDEFINED));
        KeyEvent release = new KeyEvent(
                source,
                KeyEvent.KEY_RELEASED,
                1,
                InputEvent.CTRL_DOWN_MASK,
                KeyEvent.VK_RIGHT,
                KeyEvent.CHAR_UNDEFINED);

        // when
        boolean handled = bindings.dispatchKeyEvent(release);

        // then
        assertThat(handled).isTrue();
        assertThat(pressed).containsExactly(Direction.UP);
    }

    @Test
    @DisplayName("Shift와 Ctrl을 함께 누른 채 오른쪽 방향키를 놓아도 오른쪽 이동만 멈춘다")
    void releasesDirectionWithShiftAndCtrl() {
        // given
        JPanel source = new JPanel();
        Set<Direction> pressed = EnumSet.noneOf(Direction.class);
        ArrowKeyBindings bindings = new ArrowKeyBindings(pressed);
        bindings.dispatchKeyEvent(
                new KeyEvent(source, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_RIGHT, KeyEvent.CHAR_UNDEFINED));
        bindings.dispatchKeyEvent(
                new KeyEvent(source, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_UP, KeyEvent.CHAR_UNDEFINED));
        KeyEvent release = new KeyEvent(
                source,
                KeyEvent.KEY_RELEASED,
                1,
                InputEvent.SHIFT_DOWN_MASK | InputEvent.CTRL_DOWN_MASK,
                KeyEvent.VK_RIGHT,
                KeyEvent.CHAR_UNDEFINED);

        // when
        boolean handled = bindings.dispatchKeyEvent(release);

        // then
        assertThat(handled).isTrue();
        assertThat(pressed).containsExactly(Direction.UP);
    }

    @Test
    @DisplayName("한 프레임 안에 눌렀다 뗀 방향키도 누른 순서대로 한 번씩만 꺼낸다")
    void takesQuickTapsOnceInOrder() {
        // given
        ArrowKeyBindings bindings = new ArrowKeyBindings(EnumSet.noneOf(Direction.class));
        JPanel source = new JPanel();

        // when
        for (int key : new int[] {KeyEvent.VK_UP, KeyEvent.VK_DOWN, KeyEvent.VK_UP}) {
            bindings.dispatchKeyEvent(new KeyEvent(source, KeyEvent.KEY_PRESSED, 0, 0, key, KeyEvent.CHAR_UNDEFINED));
            bindings.dispatchKeyEvent(new KeyEvent(source, KeyEvent.KEY_RELEASED, 1, 0, key, KeyEvent.CHAR_UNDEFINED));
        }
        List<Direction> presses = bindings.takePresses();
        List<Direction> nextFrame = bindings.takePresses();

        // then
        assertThat(presses).containsExactly(Direction.UP, Direction.DOWN, Direction.UP);
        assertThat(nextFrame).isEmpty();
    }

    @Test
    @DisplayName("키를 떼지 않으면 다음 프레임에도 반복 KEY_PRESSED를 무시한다")
    void ignoresAutoRepeatAcrossFrames() {
        // given
        ArrowKeyBindings bindings = new ArrowKeyBindings(EnumSet.noneOf(Direction.class));
        KeyEvent press =
                new KeyEvent(new JPanel(), KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_UP, KeyEvent.CHAR_UNDEFINED);
        bindings.dispatchKeyEvent(press);

        // when
        bindings.dispatchKeyEvent(press);
        List<Direction> firstFrame = bindings.takePresses();
        bindings.dispatchKeyEvent(press);
        List<Direction> nextFrame = bindings.takePresses();

        // then
        assertThat(firstFrame).containsExactly(Direction.UP);
        assertThat(nextFrame).isEmpty();
    }

    @Test
    @DisplayName("포커스를 잃으면 누르고 있는 방향과 아직 꺼내지 않은 누름 기록을 모두 비운다")
    void clearsHeldAndPendingKeys() {
        // given
        Set<Direction> pressed = EnumSet.noneOf(Direction.class);
        ArrowKeyBindings bindings = new ArrowKeyBindings(pressed);
        bindings.dispatchKeyEvent(
                new KeyEvent(new JPanel(), KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_DOWN, KeyEvent.CHAR_UNDEFINED));

        // when
        bindings.clear();

        // then
        assertThat(pressed).isEmpty();
        assertThat(bindings.takePresses()).isEmpty();
    }
}
