package pl.code321.playercheatsstats.replay;

import java.util.List;
import java.util.UUID;

/** Decoded replay data. Constructed only when a viewer requests a clip. */
public record ReplayClip(UUID player, long eventTime, String detectionType,
                         String context, List<ReplayFrame> frames) {
    public ReplayClip {
        frames = List.copyOf(frames);
    }
}
