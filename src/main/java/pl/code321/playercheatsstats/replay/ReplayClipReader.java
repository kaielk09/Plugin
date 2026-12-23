package pl.code321.playercheatsstats.replay;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.zip.GZIPInputStream;

/**
 * Lazy decoder for .pcr files. Call this only after an administrator chooses
 * a replay; normal recording never decodes stored clips.
 */
public final class ReplayClipReader {
    static final int MAGIC = 0x50435352; // PCSR
    static final int FORMAT_VERSION = 1;
    private static final int MAX_FRAMES = 10_000;

    private final Path replayDirectory;

    public ReplayClipReader(Path replayDirectory) {
        this.replayDirectory = replayDirectory.toAbsolutePath().normalize();
    }

    public ReplayClip read(Path requestedFile) throws IOException {
        Path file = requestedFile.toAbsolutePath().normalize();
        if (!file.startsWith(replayDirectory) || !file.getFileName().toString().endsWith(".pcr")) {
            throw new IOException("Replay path is outside the replay directory.");
        }
        if (!Files.isRegularFile(file)) throw new IOException("Replay file does not exist.");

        try (var raw = Files.newInputStream(file);
             var gzip = new GZIPInputStream(new BufferedInputStream(raw));
             var in = new DataInputStream(gzip)) {
            if (in.readInt() != MAGIC) throw new IOException("Invalid replay signature.");
            int version = in.readInt();
            if (version != FORMAT_VERSION) throw new IOException("Unsupported replay version: " + version);

            UUID player = new UUID(in.readLong(), in.readLong());
            long eventTime = in.readLong();
            String type = readString(in);
            String context = readString(in);
            int count = in.readInt();
            if (count < 1 || count > MAX_FRAMES) throw new IOException("Invalid replay frame count.");

            List<ReplayFrame> frames = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                long time = in.readLong();
                UUID world = new UUID(in.readLong(), in.readLong());
                double x = in.readDouble();
                double y = in.readDouble();
                double z = in.readDouble();
                float yaw = in.readFloat();
                float pitch = in.readFloat();
                double vx = in.readDouble();
                double vy = in.readDouble();
                double vz = in.readDouble();
                boolean onGround = in.readBoolean();
                if (!finite(x, y, z, yaw, pitch, vx, vy, vz)) {
                    throw new IOException("Replay contains invalid numeric data.");
                }
                frames.add(new ReplayFrame(time, world, x, y, z, yaw, pitch, vx, vy, vz, onGround));
            }
            return new ReplayClip(player, eventTime, type, context, frames);
        }
    }

    private static String readString(DataInputStream in) throws IOException {
        int length = in.readUnsignedShort();
        if (length > 512) throw new IOException("Replay text field is too long.");
        byte[] bytes = in.readNBytes(length);
        if (bytes.length != length) throw new IOException("Replay file ended unexpectedly.");
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static boolean finite(double... values) {
        for (double value : values) if (!Double.isFinite(value)) return false;
        return true;
    }
}
