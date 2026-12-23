package me.percydan.borderremover.devtest;

import java.lang.reflect.Field;
import java.util.Map;

/**
 * Voxy 還沒消化的範圍變更。鏡頭一格畫面移動超過它的範圍半徑時，它會把整圈範圍重新登記一次，
 * 但每格畫面只處理固定幾筆，剩下的都留在同一張表裡，躍遷越多次表就越大、畫面越慢。
 */
final class VoxyBacklog {
    private VoxyBacklog() {
    }

    static String report() {
        return Driver.client(() -> {
            try {
                Object system = Class.forName("me.cortex.voxy.client.core.IGetVoxyRenderSystem").getMethod("getNullable").invoke(null);
                Object distance = get(system, "renderDistanceTracker");
                Object ring = get(distance, "tracker");
                return ((Map<?, ?>) get(ring, "operations")).size() + " entries, ring radius " + get(ring, "radius")
                        + ", " + get(distance, "processRate") + " handled per frame";
            } catch (ReflectiveOperationException | RuntimeException e) {
                return "unknown: " + e;
            }
        });
    }

    private static Object get(Object owner, String name) throws ReflectiveOperationException {
        Field field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(owner);
    }
}
