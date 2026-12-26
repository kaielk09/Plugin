package ac.grim.grimac.utils.viaversion;

import ac.grim.grimac.utils.viaversion.ViaMovementTranslator.StartImmediatelyMode;
import lombok.experimental.UtilityClass;

/** ViaVersion is an optional integration and is deliberately not linked by this plugin. */
@UtilityClass
public class ViaVersionUtil {
    public static final boolean isAvailable = false;

    public static StartImmediatelyMode getStartImmediatelyMode() {
        return StartImmediatelyMode.FALSE;
    }
}
