package ac.grim.grimac.utils.viaversion;

import ac.grim.grimac.utils.viaversion.ViaMovementTranslator.StartImmediatelyMode;
import lombok.experimental.UtilityClass;

/**
 * ViaVersion integration is intentionally disabled in PlayerCHEATSStats.
 * Grim uses PacketEvents' native protocol support until this integration is
 * deliberately reintroduced.
 */
@UtilityClass
public class ViaVersionUtil {
    public static final boolean isAvailable = false;

    public static StartImmediatelyMode getStartImmediatelyMode() {
        return StartImmediatelyMode.FALSE;
    }
}
