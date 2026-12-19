package networkgame.client.audio;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 실제 오디오 장치 없이 화면별 재생 순서를 검증한다. */
public final class RecordingAudio {
    private final List<String> events = new ArrayList<>();
    private final Map<String, String> names = new HashMap<>();
    private final SoundPlayer soundPlayer;

    public RecordingAudio() {
        for (var music : SoundPlayer.Music.values()) names.put(music.path, music.name());
        for (var effect : SoundPlayer.Effect.values()) names.put(effect.path, effect.name());
        try {
            soundPlayer = SoundPlayer.loadWith(Track::new);
        } catch (IOException failure) {
            throw new AssertionError(failure);
        }
    }

    public SoundPlayer player() {
        return soundPlayer;
    }

    public List<String> events() {
        return List.copyOf(events);
    }

    private final class Track implements Sound {
        private final String name;

        Track(String path) {
            name = names.get(path);
        }

        @Override
        public void playFromStart() {
            events.add("play " + name);
        }

        @Override
        public int durationMillis() {
            return 0;
        }

        @Override
        public void loop() {
            events.add("loop " + name);
        }

        @Override
        public void stop() {
            events.add("stop " + name);
        }

        @Override
        public void rewind() {
            events.add("rewind " + name);
        }

        @Override
        public void close() {
            events.add("close " + name);
        }
    }
}
