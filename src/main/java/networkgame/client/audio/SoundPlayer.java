package networkgame.client.audio;

import java.io.IOException;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import javax.sound.sampled.AudioSystem;
import javax.swing.Timer;
import networkgame.protocol.MiniGameType;

/**
 * 효과음과 배경음악을 재생한다. 모든 소리는 {@link #load()}에서 미리 메모리에 올리고, 재생할 때는 파일을 읽지 않는다.
 *
 * <p>{@link #load()}는 창을 띄우기 전 시작 스레드에서, 나머지 메서드는 EDT에서만 호출한다. 그래서 상태에 동기화를 두지 않는다.
 */
public final class SoundPlayer implements AutoCloseable {

    /** 효과음 종류. */
    public enum Effect {
        WOOD_CLICK("audio/sfx/wood-click.wav"),
        READY("audio/sfx/ready.wav"),
        CANCEL_READY("audio/sfx/cancel-ready.wav"),
        COUNTDOWN("audio/sfx/countdown.wav"),
        START("audio/sfx/start.wav"),
        DOG_WARNING("audio/sfx/dog-warning.wav"),
        CHARGE("audio/sfx/charge.wav"),
        HIT("audio/sfx/hit.wav"),
        OUT("audio/sfx/out.wav"),
        TRAIN_DOOR("audio/sfx/train-door.wav"),
        TRAIN_COUNT_UP("audio/sfx/train-count-up.wav"),
        TRAIN_COUNT_DOWN("audio/sfx/train-count-down.wav"),
        TIME_UP("audio/sfx/time-up.wav"),
        VICTORY("audio/sfx/victory.wav");

        final String path;

        Effect(String path) {
            this.path = path;
        }
    }

    /** 배경음악 종류. */
    public enum Music {
        BLUE_HOUR_BAKERY("audio/bgm/blue-hour-bakery-loop.wav"),
        ALLEY_CAT_SHUFFLE("audio/bgm/alley-cat-shuffle-loop.wav"),
        DINING_CAR("audio/bgm/dining-car-loop.wav");

        final String path;

        public static Music forGame(MiniGameType type) {
            return switch (type) {
                case DODGE -> ALLEY_CAT_SHUFFLE;
                case TRAIN -> DINING_CAR;
            };
        }

        Music(String path) {
            this.path = path;
        }
    }

    /** 리소스 경로의 소리를 연다. */
    @FunctionalInterface
    interface SoundOpener {
        Sound open(String path) throws IOException;
    }

    private final Map<Effect, Sound> effects;
    private final Map<Music, Sound> musics;
    private final EnumSet<Effect> playedEffects = EnumSet.noneOf(Effect.class);
    private Timer nextEffect;
    private Music currentMusic;
    private boolean muted;

    private SoundPlayer(Map<Effect, Sound> effects, Map<Music, Sound> musics) {
        this.effects = effects;
        this.musics = musics;
    }

    /**
     * 모든 효과음과 배경음악을 불러 둔다. 오디오 장치가 없으면 소리를 내지 않는 플레이어가 된다.
     *
     * @throws IOException 소리 파일이 없거나 읽을 수 없는 경우
     */
    public static SoundPlayer load() throws IOException {
        return loadWith(path -> ClipSound.open(path, AudioSystem::getClip));
    }

    static SoundPlayer loadWith(SoundOpener opener) throws IOException {
        Map<Effect, Sound> effects = new EnumMap<>(Effect.class);
        Map<Music, Sound> musics = new EnumMap<>(Music.class);
        SoundPlayer player = new SoundPlayer(effects, musics);
        try {
            for (Effect effect : Effect.values()) {
                effects.put(effect, opener.open(effect.path));
            }
            for (Music music : Music.values()) {
                musics.put(music, opener.open(music.path));
            }
            return player;
        } catch (IOException | RuntimeException e) {
            // 반환하지 못한 플레이어는 호출부가 닫을 수 없으므로, 지금까지 연 소리를 여기서 닫는다.
            player.close();
            throw e;
        }
    }

    public void play(Effect effect) {
        if (!muted) {
            effects.get(effect).playFromStart();
            playedEffects.add(effect);
        }
    }

    /** 첫 효과음의 길이만큼 기다린 뒤 EDT에서 다음 소리를 재생한다. */
    public void playThen(Effect first, Effect next) {
        if (muted) return;
        cancelNextEffect();
        play(first);
        int delay = effects.get(first).durationMillis();
        if (delay == 0) {
            play(next);
            return;
        }
        nextEffect = new Timer(delay, event -> {
            if (!event.getSource().equals(nextEffect)) return;
            nextEffect = null;
            effects.get(first).stop();
            playedEffects.remove(first);
            play(next);
        });
        nextEffect.setRepeats(false);
        nextEffect.start();
    }

    private void cancelNextEffect() {
        if (nextEffect == null) return;
        nextEffect.stop();
        nextEffect = null;
    }

    /** 배경음악을 처음부터 반복한다. 이미 같은 곡이 나오고 있으면 그대로 둔다. */
    public void playMusic(Music music) {
        if (music == currentMusic) {
            return;
        }
        stopMusic();
        currentMusic = music;
        Sound sound = musics.get(music);
        sound.rewind();
        if (!muted) {
            sound.loop();
        }
    }

    public void stopMusic() {
        if (currentMusic != null) {
            musics.get(currentMusic).stop();
            currentMusic = null;
        }
    }

    /** 화면을 떠날 때 이전 화면의 짧은 효과음까지 정리한다. */
    public void stopAll() {
        stopMusic();
        stopEffectsExcept(Set.of());
    }

    /** 화면 전환 직전에 시작한 효과음 하나만 끝까지 재생한다. */
    public void stopAllExcept(Effect keepPlaying) {
        stopMusic();
        stopEffectsExcept(Set.of(keepPlaying));
    }

    private void stopEffectsExcept(Set<Effect> keepPlaying) {
        cancelNextEffect();
        for (Effect effect : playedEffects) {
            if (!keepPlaying.contains(effect)) effects.get(effect).stop();
        }
        playedEffects.retainAll(keepPlaying);
    }

    /** 음소거를 켜고 끈다. 켜면 배경음악을 멈추고, 끄면 멈춘 자리부터 이어서 반복한다. */
    public void toggleMute() {
        muted = !muted;
        if (muted) stopEffectsExcept(Set.of());
        if (currentMusic == null) {
            return;
        }
        Sound music = musics.get(currentMusic);
        if (muted) {
            music.stop();
        } else {
            music.loop();
        }
    }

    public boolean isMuted() {
        return muted;
    }

    @Override
    public void close() {
        cancelNextEffect();
        effects.values().forEach(Sound::close);
        musics.values().forEach(Sound::close);
    }
}
