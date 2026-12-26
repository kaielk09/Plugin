package ac.grim.grimac.manager.init.start;

/** ViaVersion/ViaBackwards hooks are intentionally disabled for this build. */
public class ViaVersion implements StartableInitable {
    @Override
    public void start() {
        // No external protocol-plugin integration.
    }
}
