package networkgame.client.audio;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.UnsupportedAudioFileException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** WAV 전체를 {@link Clip}에 올려 두고 재생한다. */
final class ClipSound implements Sound {

    private static final Logger log = LoggerFactory.getLogger(ClipSound.class);

    /** 오디오 장치에서 빈 {@link Clip}을 얻는다. 테스트에서 장치 없는 상황을 흉내 내려고 분리했다. */
    @FunctionalInterface
    interface ClipFactory {
        Clip create() throws LineUnavailableException;
    }

    private final Clip clip;

    private ClipSound(Clip clip) {
        this.clip = clip;
    }

    /**
     * 리소스의 WAV를 읽어 {@link Clip}에 올린다. 오디오 장치를 쓸 수 없으면 경고만 남기고 {@link Sound#SILENT}를 돌려준다.
     *
     * @param path 리소스 루트 기준 경로. 앞에 {@code /}를 붙이지 않는다
     * @throws IOException 파일이 없거나 지원하지 않는 형식인 경우
     */
    static Sound open(String path, ClipFactory clips) throws IOException {
        try (AudioInputStream audio = readAudio(path)) {
            Clip clip = clips.create();
            clip.open(audio);
            return new ClipSound(clip);
        } catch (LineUnavailableException | IllegalArgumentException | SecurityException e) {
            // 오디오 장치가 없는 PC나 CI에서도 게임은 소리 없이 계속한다.
            log.warn("오디오 장치를 쓸 수 없어 소리 없이 진행합니다. path={} reason={}", path, e.toString());
            return SILENT;
        }
    }

    static AudioInputStream readAudio(String path) throws IOException {
        InputStream resource = ClipSound.class.getResourceAsStream("/" + path);
        if (resource == null) {
            throw new IOException("소리 파일이 없습니다. " + path);
        }
        try {
            // getAudioInputStream은 형식을 판별하려고 mark/reset을 쓰므로 버퍼 스트림으로 감싼다.
            return AudioSystem.getAudioInputStream(new BufferedInputStream(resource));
        } catch (UnsupportedAudioFileException e) {
            resource.close();
            throw new IOException("지원하지 않는 소리 형식입니다. " + path, e);
        }
    }

    @Override
    public void playFromStart() {
        clip.stop();
        clip.setFramePosition(0);
        clip.start();
    }

    @Override
    public int durationMillis() {
        return Math.toIntExact(Math.ceilDiv(clip.getMicrosecondLength(), 1000L));
    }

    @Override
    public void loop() {
        clip.loop(Clip.LOOP_CONTINUOUSLY);
    }

    @Override
    public void stop() {
        clip.stop();
    }

    @Override
    public void rewind() {
        clip.setFramePosition(0);
    }

    @Override
    public void close() {
        clip.close();
    }
}
