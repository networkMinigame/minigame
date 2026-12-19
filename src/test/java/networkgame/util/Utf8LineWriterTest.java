package networkgame.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class Utf8LineWriterTest {
    @Test
    @DisplayName("한글 메시지마다 줄바꿈을 붙이고 버퍼를 즉시 비운다")
    void flushesUtf8Line() throws IOException {
        // given
        var bytes = new ByteArrayOutputStream();
        var out = new BufferedOutputStream(bytes);

        // when
        Utf8LineWriter.writeLine(out, "고양이");

        // then
        assertThat(bytes.toString(StandardCharsets.UTF_8)).isEqualTo("고양이\n");
    }
}
