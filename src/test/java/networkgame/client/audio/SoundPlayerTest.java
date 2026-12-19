package networkgame.client.audio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import javax.swing.SwingUtilities;
import networkgame.client.audio.SoundPlayer.Effect;
import networkgame.client.audio.SoundPlayer.Music;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SoundPlayerTest {

    private record Call(String path, String action) {}

    /** 호출된 재생 동작을 순서대로 기록하는 가짜 소리. */
    private record RecordingSound(String path, List<Call> calls, int durationMillis, Runnable onPlay) implements Sound {
        RecordingSound(String path, List<Call> calls) {
            this(path, calls, 0, () -> {});
        }

        List<String> actions() {
            return calls.stream()
                    .filter(call -> call.path().equals(path))
                    .map(Call::action)
                    .toList();
        }

        @Override
        public void playFromStart() {
            calls.add(new Call(path, "playFromStart"));
            onPlay.run();
        }

        @Override
        public void loop() {
            calls.add(new Call(path, "loop"));
        }

        @Override
        public void stop() {
            calls.add(new Call(path, "stop"));
        }

        @Override
        public void rewind() {
            calls.add(new Call(path, "rewind"));
        }

        @Override
        public void close() {
            calls.add(new Call(path, "close"));
        }
    }

    private final List<Call> calls = new ArrayList<>();
    private final Map<String, RecordingSound> recordingSounds = new HashMap<>();
    private SoundPlayer soundPlayer;

    @BeforeEach
    void setUp() throws IOException {
        soundPlayer = SoundPlayer.loadWith(
                path -> recordingSounds.computeIfAbsent(path, key -> new RecordingSound(key, calls)));
    }

    private List<String> effectCalls(Effect effect) {
        return recordingSounds.get(effect.path).actions();
    }

    private List<String> musicCalls(Music music) {
        return recordingSounds.get(music.path).actions();
    }

    @Test
    @DisplayName("시작할 때 모든 효과음과 배경음악을 미리 연다")
    void opensEverySoundOnLoad() {
        // given
        int soundCount = Effect.values().length + Music.values().length;

        // when
        int opened = recordingSounds.size();

        // then
        assertThat(opened).isEqualTo(soundCount);
    }

    @Test
    @DisplayName("효과음은 처음부터 한 번 재생한다")
    void playsEffectFromStart() {
        // given
        Effect effect = Effect.READY;

        // when
        soundPlayer.play(effect);

        // then
        assertThat(effectCalls(effect)).containsExactly("playFromStart");
    }

    @Test
    @DisplayName("음소거 중에는 효과음을 재생하지 않는다")
    void skipsEffectWhileMuted() {
        // given
        soundPlayer.toggleMute();

        // when
        soundPlayer.play(Effect.READY);

        // then
        assertThat(effectCalls(Effect.READY)).isEmpty();
    }

    @Test
    @DisplayName("배경음악은 처음으로 돌린 뒤 반복 재생한다")
    void loopsMusicFromStart() {
        // given
        Music music = Music.BLUE_HOUR_BAKERY;

        // when
        soundPlayer.playMusic(music);

        // then
        assertThat(musicCalls(music)).containsExactly("rewind", "loop");
    }

    @Test
    @DisplayName("다른 곡을 요청하면 이전 곡을 멈춘 뒤 새 곡을 처음부터 반복한다")
    void stopsPreviousMusicBeforeStartingNextTrack() {
        // given
        Music lobby = Music.BLUE_HOUR_BAKERY;
        Music dodge = Music.ALLEY_CAT_SHUFFLE;
        soundPlayer.playMusic(lobby);

        // when
        soundPlayer.playMusic(dodge);

        // then
        assertThat(calls)
                .containsExactly(
                        new Call(lobby.path, "rewind"),
                        new Call(lobby.path, "loop"),
                        new Call(lobby.path, "stop"),
                        new Call(dodge.path, "rewind"),
                        new Call(dodge.path, "loop"));
    }

    @Test
    @DisplayName("이미 나오는 배경음악을 다시 요청하면 처음부터 다시 틀지 않는다")
    void keepsSameMusicPlaying() {
        // given
        Music music = Music.BLUE_HOUR_BAKERY;
        soundPlayer.playMusic(music);

        // when
        soundPlayer.playMusic(music);

        // then
        assertThat(musicCalls(music)).containsExactly("rewind", "loop");
    }

    @Test
    @DisplayName("배경음악을 멈추면 다시 요청할 때 처음부터 반복한다")
    void restartsMusicAfterStop() {
        // given
        Music music = Music.BLUE_HOUR_BAKERY;
        soundPlayer.playMusic(music);
        soundPlayer.stopMusic();

        // when
        soundPlayer.playMusic(music);

        // then
        assertThat(musicCalls(music)).containsExactly("rewind", "loop", "stop", "rewind", "loop");
    }

    @Test
    @DisplayName("음소거를 켜면 배경음악을 멈추고, 끄면 이어서 반복한다")
    void muteTogglePausesAndResumesMusic() {
        // given
        Music music = Music.BLUE_HOUR_BAKERY;
        soundPlayer.playMusic(music);

        // when
        soundPlayer.toggleMute();
        soundPlayer.toggleMute();

        // then
        assertThat(musicCalls(music)).containsExactly("rewind", "loop", "stop", "loop");
        assertThat(soundPlayer.isMuted()).isFalse();
    }

    @Test
    @DisplayName("음소거 중에 고른 배경음악은 음소거를 끌 때 재생한다")
    void startsMusicChosenWhileMutedOnUnmute() {
        // given
        Music music = Music.BLUE_HOUR_BAKERY;
        soundPlayer.toggleMute();
        soundPlayer.playMusic(music);

        // when
        soundPlayer.toggleMute();

        // then
        assertThat(musicCalls(music)).containsExactly("rewind", "loop");
    }

    @Test
    @DisplayName("멈춘 배경음악은 음소거를 꺼도 다시 나오지 않는다")
    void stoppedMusicStaysSilentAfterUnmute() {
        // given
        Music music = Music.BLUE_HOUR_BAKERY;
        soundPlayer.playMusic(music);
        soundPlayer.stopMusic();
        soundPlayer.toggleMute();

        // when
        soundPlayer.toggleMute();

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
            return opened.computeIfAbsent(path, key -> new RecordingSound(key, calls));
        };

        // when
        Throwable failure = catchThrowable(() -> SoundPlayer.loadWith(failOnMusic));

        // then
        assertThat(failure).isInstanceOf(IOException.class);
        assertThat(opened).hasSize(Effect.values().length);
        assertThat(opened.values())
                .allSatisfy(sound -> assertThat(sound.actions()).containsExactly("close"));
    }

    @Test
    @DisplayName("음소거하면 이미 재생 중이던 효과음도 멈춘다")
    void mutingStopsPlayingEffects() {
        // given
        soundPlayer.play(Effect.VICTORY);

        // when
        soundPlayer.toggleMute();

        // then
        assertThat(effectCalls(Effect.VICTORY)).containsExactly("playFromStart", "stop");
    }

    @Test
    @DisplayName("연결이 끊겨 전체 정리한 뒤에는 음소거를 풀어도 음악이 재개되지 않는다")
    void stopAllClearsMusicAndStopsEffects() {
        // given
        soundPlayer.playMusic(Music.DINING_CAR);
        soundPlayer.play(Effect.TRAIN_DOOR);

        // when
        soundPlayer.stopAll();
        soundPlayer.toggleMute();
        soundPlayer.toggleMute();

        // then
        assertThat(effectCalls(Effect.TRAIN_DOOR)).containsExactly("playFromStart", "stop");
        assertThat(musicCalls(Music.DINING_CAR)).containsExactly("rewind", "loop", "stop");
    }

    @Test
    @DisplayName("종료음이 끝나면 승리음을 이어서 한 번만 재생한다")
    void playsVictoryAfterTimeUp() throws Exception {
        // given
        CountDownLatch victoryStarted = new CountDownLatch(1);
        SoundPlayer audio = SoundPlayer.loadWith(path -> new RecordingSound(path, calls, 15, () -> {
            if (path.equals(Effect.VICTORY.path)) victoryStarted.countDown();
        }));

        // when
        SwingUtilities.invokeAndWait(() -> audio.playThen(Effect.TIME_UP, Effect.VICTORY));
        boolean started = victoryStarted.await(3, TimeUnit.SECONDS);

        // then
        assertThat(started).isTrue();
        assertThat(calls)
                .containsExactly(
                        new Call(Effect.TIME_UP.path, "playFromStart"),
                        new Call(Effect.TIME_UP.path, "stop"),
                        new Call(Effect.VICTORY.path, "playFromStart"));
    }

    @Test
    @DisplayName("종료음 도중에 음소거하면 해제해도 예약한 승리음이 재생되지 않는다")
    void cancelsPendingVictoryOnMute() throws Exception {
        assertVictoryCancelled(audio -> {
            audio.toggleMute();
            audio.toggleMute();
        });
    }

    @Test
    @DisplayName("종료음 도중에 화면을 떠나면 예약한 승리음이 재생되지 않는다")
    void cancelsPendingVictoryOnScreenChange() throws Exception {
        assertVictoryCancelled(SoundPlayer::stopAll);
    }

    @Test
    @DisplayName("종료음 도중에 재생기를 닫으면 예약한 승리음이 재생되지 않는다")
    void cancelsPendingVictoryOnClose() throws Exception {
        assertVictoryCancelled(SoundPlayer::close);
    }

    private void assertVictoryCancelled(Consumer<SoundPlayer> interruptPlayback) throws Exception {
        // given
        CountDownLatch elapsed = new CountDownLatch(1);
        SoundPlayer audio = SoundPlayer.loadWith(path -> new RecordingSound(path, calls, 15, () -> {}));

        // when
        SwingUtilities.invokeAndWait(() -> {
            audio.playThen(Effect.TIME_UP, Effect.VICTORY);
            interruptPlayback.accept(audio);
            javax.swing.Timer afterDelay = new javax.swing.Timer(50, event -> elapsed.countDown());
            afterDelay.setRepeats(false);
            afterDelay.start();
        });
        boolean finished = elapsed.await(3, TimeUnit.SECONDS);

        // then
        assertThat(finished).isTrue();
        assertThat(calls).doesNotContain(new Call(Effect.VICTORY.path, "playFromStart"));
    }

    @Test
    @DisplayName("닫으면 불러 둔 소리를 모두 닫는다")
    void closesEverySound() {
        // when
        soundPlayer.close();

        // then
        assertThat(recordingSounds.values())
                .allSatisfy(sound -> assertThat(sound.actions()).containsExactly("close"));
    }
}
