package ac.grim.grimac.utils.reflection;

import lombok.experimental.UtilityClass;

import java.lang.reflect.Method;
import java.util.UUID;

@UtilityClass
public class GeyserUtil {
    private static final String FLOODGATE_API = "org.geysermc.floodgate.api.FloodgateApi";
    private static final String GEYSER_API = "org.geysermc.api.Geyser";

    /**
     * Detects Bedrock players without requiring Geyser/Floodgate as compile-time
     * dependencies. Both integrations remain optional at runtime.
     */
    public static boolean isBedrockPlayer(UUID uuid) {
        if (uuid == null) {
            return false;
        }

        if (isFloodgatePlayer(uuid)) {
            return true;
        }

        return isGeyserPlayer(uuid);
    }

    private static boolean isFloodgatePlayer(UUID uuid) {
        try {
            Class<?> apiClass = Class.forName(FLOODGATE_API);
            Object api = apiClass.getMethod("getInstance").invoke(null);
            Method method = apiClass.getMethod("isFloodgatePlayer", UUID.class);
            return Boolean.TRUE.equals(method.invoke(api, uuid));
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return false;
        }
    }

    private static boolean isGeyserPlayer(UUID uuid) {
        try {
            Class<?> apiClass = Class.forName(GEYSER_API);
            Object api = apiClass.getMethod("api").invoke(null);
            Method method = api.getClass().getMethod("isBedrockPlayer", UUID.class);
            return Boolean.TRUE.equals(method.invoke(api, uuid));
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return false;
        }
    }
}
