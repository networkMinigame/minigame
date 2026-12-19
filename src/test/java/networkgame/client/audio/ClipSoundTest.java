package networkgame.client.audio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.io.IOException;
import java.io.OutputStream;
import java.util.stream.Stream;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import networkgame.client.audio.SoundPlayer.Effect;
import networkgame.client.audio.SoundPlayer.Music;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class ClipSoundTest {

    static Stream<String> soundPaths() {
        return Stream.concat(
                Stream.of(Effect.values()).map(effect -> effect.path),
                Stream.of(Music.values()).map(music -> music.path));
    }

    @ParameterizedTest
    @MethodSource("soundPaths")
    @DisplayName("리소스의 소리 파일을 오디오 장치 없이 해석할 수 있다")
    void decodesEverySoundResource(String path) throws IOException {
        // when
        try (AudioInputStream audio = ClipSound.readAudio(path)) {
            long bytesRead = audio.transferTo(OutputStream.nullOutputStream());

            // then
            assertThat(audio.getFrameLength()).isPositive();
            assertThat(bytesRead)
                    .isEqualTo(audio.getFrameLength() * audio.getFormat().getFrameSize());
        }
    }

    @Test
    @DisplayName("오디오 장치를 쓸 수 없으면 소리 없이 진행한다")
    void fallsBackToSilentWithoutAudioDevice() throws IOException {
        // given
        ClipSound.ClipFactory noDevice = () -> {
            throw new LineUnavailableException("장치 없음");
        };

        // when
        Sound sound = ClipSound.open(Effect.READY.path, noDevice);

        // then
        assertThat(sound).isSameAs(Sound.SILENT);
    }

    @Test
    @DisplayName("없는 소리 파일을 열면 IOException을 던진다")
    void rejectsMissingResource() {
        // given
        String missing = "audio/sfx/missing.wav";

        // when
        Throwable failure = catchThrowable(() -> ClipSound.open(missing, AudioSystem::getClip));

        // then
        assertThat(failure).isInstanceOf(IOException.class);
    }
}
