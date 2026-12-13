package networkgame.client.audio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import networkgame.client.audio.SoundPlayer.Effect;
import networkgame.client.audio.SoundPlayer.Music;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SoundPlayerTest {

    /** 호출된 재생 동작을 순서대로 기록하는 가짜 소리. */
    private static final class RecordingSound implements Sound {
        final List<String> calls = new ArrayList<>();

        @Override
        public void playFromStart() {
            calls.add("playFromStart");
        }

        @Override
        public void loop() {
            calls.add("loop");
        }

        @Override
        public void stop() {
            calls.add("stop");
        }

        @Override
        public void rewind() {
            calls.add("rewind");
        }

        @Override
        public void close() {
            calls.add("close");
        }
    }

    private final Map<String, RecordingSound> sounds = new HashMap<>();
    private SoundPlayer player;

    @BeforeEach
    void setUp() throws IOException {
        player = SoundPlayer.loadWith(path -> sounds.computeIfAbsent(path, ignored -> new RecordingSound()));
    }

    private List<String> effectCalls(Effect effect) {
        return sounds.get(effect.path).calls;
    }

    private List<String> musicCalls(Music music) {
        return sounds.get(music.path).calls;
    }

    @Test
    @DisplayName("시작할 때 모든 효과음과 배경음악을 미리 연다")
    void opensEverySoundOnLoad() {
        // given
        int soundCount = Effect.values().length + Music.values().length;

        // when
        int opened = sounds.size();

        // then
        assertThat(opened).isEqualTo(soundCount);
    }

    @Test
    @DisplayName("효과음은 처음부터 한 번 재생한다")
    void playsEffectFromStart() {
        // given
        Effect effect = Effect.MEOW;

        // when
        player.play(effect);

        // then
        assertThat(effectCalls(effect)).containsExactly("playFromStart");
    }

    @Test
    @DisplayName("음소거 중에는 효과음을 재생하지 않는다")
    void skipsEffectWhileMuted() {
        // given
        player.toggleMute();

        // when
        player.play(Effect.MEOW);

        // then
        assertThat(effectCalls(Effect.MEOW)).isEmpty();
    }

    @Test
    @DisplayName("배경음악은 처음으로 돌린 뒤 반복 재생한다")
    void loopsMusicFromStart() {
        // given
        Music music = Music.FLOWERBED_FIELDS;

        // when
        player.playMusic(music);

        // then
        assertThat(musicCalls(music)).containsExactly("rewind", "loop");
    }

    @Test
    @DisplayName("이미 나오는 배경음악을 다시 요청하면 처음부터 다시 틀지 않는다")
    void keepsSameMusicPlaying() {
        // given
        Music music = Music.FLOWERBED_FIELDS;
        player.playMusic(music);

        // when
        player.playMusic(music);

        // then
        assertThat(musicCalls(music)).containsExactly("rewind", "loop");
    }

    @Test
    @DisplayName("배경음악을 멈추면 다시 요청할 때 처음부터 반복한다")
    void restartsMusicAfterStop() {
        // given
        Music music = Music.FLOWERBED_FIELDS;
        player.playMusic(music);
        player.stopMusic();

        // when
        player.playMusic(music);

        // then
        assertThat(musicCalls(music)).containsExactly("rewind", "loop", "stop", "rewind", "loop");
    }

    @Test
    @DisplayName("음소거를 켜면 배경음악을 멈추고, 끄면 이어서 반복한다")
    void muteTogglePausesAndResumesMusic() {
        // given
        Music music = Music.FLOWERBED_FIELDS;
        player.playMusic(music);

        // when
        player.toggleMute();
        player.toggleMute();

        // then
        assertThat(musicCalls(music)).containsExactly("rewind", "loop", "stop", "loop");
        assertThat(player.isMuted()).isFalse();
    }

    @Test
    @DisplayName("음소거 중에 고른 배경음악은 음소거를 끌 때 재생한다")
    void startsMusicChosenWhileMutedOnUnmute() {
        // given
        Music music = Music.FLOWERBED_FIELDS;
        player.toggleMute();
        player.playMusic(music);

        // when
        player.toggleMute();

        // then
        assertThat(musicCalls(music)).containsExactly("rewind", "loop");
    }

    @Test
    @DisplayName("멈춘 배경음악은 음소거를 꺼도 다시 나오지 않는다")
    void stoppedMusicStaysSilentAfterUnmute() {
        // given
        Music music = Music.FLOWERBED_FIELDS;
        player.playMusic(music);
        player.stopMusic();
        player.toggleMute();

        // when
        player.toggleMute();

        // then
        assertThat(musicCalls(music)).containsExactly("rewind", "loop", "stop");
    }

    @Test
    @DisplayName("배경음악을 열지 못하면 먼저 연 효과음을 닫고 예외를 던진다")
    void closesOpenedSoundsWhenLoadingFails() {
        // given
        Map<String, RecordingSound> opened = new HashMap<>();
        SoundPlayer.SoundOpener failOnMusic = path -> {
            if (path.startsWith("audio/bgm/")) {
                throw new IOException("깨진 파일");
            }
            return opened.computeIfAbsent(path, ignored -> new RecordingSound());
        };

        // when, then
        assertThatThrownBy(() -> SoundPlayer.loadWith(failOnMusic)).isInstanceOf(IOException.class);
        assertThat(opened.get(Effect.MEOW.path).calls).containsExactly("close");
    }

    @Test
    @DisplayName("닫으면 불러 둔 소리를 모두 닫는다")
    void closesEverySound() {
        // when
        player.close();

        // then
        assertThat(sounds.values()).allSatisfy(sound -> assertThat(sound.calls).containsExactly("close"));
    }
}
