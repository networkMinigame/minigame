package networkgame.util;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.io.OutputStream;

public final class Utf8LineWriter {
    private Utf8LineWriter() {}

    public static void writeLine(OutputStream out, String line) throws IOException {
        out.write(line.getBytes(UTF_8));
        out.write('\n');
        out.flush();
    }
}
