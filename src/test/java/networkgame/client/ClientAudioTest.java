package networkgame.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.awt.GraphicsEnvironment;
import java.awt.event.KeyEvent;
import java.awt.event.WindowEvent;
import java.lang.reflect.InvocationTargetException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import networkgame.client.audio.RecordingAudio;
import networkgame.client.audio.SoundPlayer;
import networkgame.client.network.Client;
import networkgame.client.view.MuteButton;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ClientAudioTest {
    @Test
    @DisplayName("음소거 버튼을 누르면 재생기 상태와 버튼 안내가 함께 바뀐다")
    void togglesMuteWithoutTakingKeyboardFocus() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            SoundPlayer sounds = new RecordingAudio().player();
            JToggleButton button = MuteButton.create(sounds.isMuted(), sounds::toggleMute);

            // when
            button.doClick(0);

            // then
            assertThat(sounds.isMuted()).isTrue();
            assertThat(button.getAccessibleContext().getAccessibleName()).isEqualTo("소리 켜기");
            assertThat(button.isFocusable()).isFalse();
        });
    }

    @Test
    @DisplayName("화면에서 M으로 끈 소리를 Esc 창이 그대로 표시하고 M으로 다시 켠다")
    void sharesShortcutAndMuteStateWithDialog() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            SoundPlayer sounds = new RecordingAudio().player();
            JComponent screen = new javax.swing.JRootPane();
            MuteButton.bindShortcut(screen, sounds::toggleMute);
            KeyStroke key = KeyStroke.getKeyStroke(KeyEvent.VK_M, 0, true);

            // when
            screen.getActionForKeyStroke(key).actionPerformed(new java.awt.event.ActionEvent(screen, 0, "M"));
            JToggleButton button = MuteButton.create(sounds.isMuted(), sounds::toggleMute);
            boolean mutedAtOpen = button.isSelected();
            button.getActionForKeyStroke(key).actionPerformed(new java.awt.event.ActionEvent(button, 0, "M"));

            // then
            assertThat(mutedAtOpen).isTrue();
            assertThat(button.isSelected()).isFalse();
            assertThat(sounds.isMuted()).isFalse();
        });
    }

    @Test
    @DisplayName("새 창 시작 중 예상하지 못한 예외가 나도 연결을 닫고 예외는 호출자에게 전달한다")
    void closesNewConnectionWhenWindowStartFails() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        try (ServerSocket listener = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            // given
            Client client = new Client(listener.getInetAddress().getHostAddress(), listener.getLocalPort());
            try (Socket peer = listener.accept()) {
                peer.setSoTimeout(3000);
                ClientMain app = new ClientMain(new RecordingAudio().player());
                IllegalStateException failure = new IllegalStateException("창 시작 실패");

                // when
                Throwable error =
                        catchThrowable(() -> SwingUtilities.invokeAndWait(() -> app.startWindow(client, window -> {
                            throw failure;
                        })));

                // then
                assertThat(error).isInstanceOf(InvocationTargetException.class).hasCause(failure);
                assertThat(peer.getInputStream().read()).isEqualTo(-1);
            } finally {
                client.close();
            }
        }
    }

    @Test
    @DisplayName("재접속 전 창이 닫혀도 새 창에서 소리를 유지하고 마지막 창에서만 해제한다")
    void closesAudioOnlyWithTheCurrentWindow() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        SwingUtilities.invokeAndWait(() -> {
            // given
            RecordingAudio audio = new RecordingAudio();
            ClientMain app = new ClientMain(audio.player());
            JFrame first = new JFrame();
            JFrame second = new JFrame();
            app.installAudio(first);
            app.installAudio(second);

            // when
            first.dispatchEvent(new WindowEvent(first, WindowEvent.WINDOW_CLOSED));
            audio.player().playMusic(SoundPlayer.Music.BLUE_HOUR_BAKERY);
            second.dispatchEvent(new WindowEvent(second, WindowEvent.WINDOW_CLOSED));

            // then
            assertThat(audio.events()).startsWith("rewind BLUE_HOUR_BAKERY", "loop BLUE_HOUR_BAKERY");
            assertThat(audio.events().stream().filter(event -> event.startsWith("close ")))
                    .hasSize(SoundPlayer.Music.values().length + SoundPlayer.Effect.values().length);
        });
    }
}
