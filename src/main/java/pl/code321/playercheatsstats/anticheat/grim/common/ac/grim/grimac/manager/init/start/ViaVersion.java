package ac.grim.grimac.manager.init.start;

/** Optional ViaVersion integration is disabled in the standalone PlayerCHEATSStats build. */
public final class ViaVersion implements StartableInitable {
    @Override
    public void start() {
        // Intentionally empty: protocol handling is provided by PacketEvents.
    }
}
