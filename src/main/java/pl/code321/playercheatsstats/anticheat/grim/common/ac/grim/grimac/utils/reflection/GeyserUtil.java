package ac.grim.grimac.utils.reflection;

import lombok.experimental.UtilityClass;

import java.util.UUID;

/** Geyser/Floodgate integration is disabled until it is explicitly implemented. */
@UtilityClass
public class GeyserUtil {
    public static boolean isBedrockPlayer(UUID uuid) {
        return false;
    }
}
