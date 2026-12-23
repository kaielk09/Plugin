package pl.code321.playercheatsstats.replay;

import java.util.UUID;

/** One immutable movement sample in a dormant replay clip. */
public record ReplayFrame(long time, UUID world, double x, double y, double z,
                          float yaw, float pitch, double velocityX, double velocityY,
                          double velocityZ, boolean onGround) {}
