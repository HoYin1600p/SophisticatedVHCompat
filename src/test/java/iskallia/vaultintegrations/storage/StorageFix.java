package iskallia.vaultintegrations.storage;

import java.util.EnumMap;
import java.util.Map;

/** Test-only stub mirroring VaultIntegrations' StorageFix API for plugin reflection tests. */
public enum StorageFix {
    SOPHISTICATED_HOTBAR_SWAP,
    SOPHISTICATED_COMPRESSION_SLOT_LIMITS,
    THROWING_FIX;

    private static final Map<StorageFix, Boolean> ACTIVE = new EnumMap<>(StorageFix.class);
    private static boolean throwOnQuery;

    public static void reset() {
        ACTIVE.clear();
        throwOnQuery = false;
    }

    public static void setActive(StorageFix fix, boolean active) {
        ACTIVE.put(fix, active);
    }

    public static void setThrowOnQuery(boolean value) {
        throwOnQuery = value;
    }

    public boolean isActive() {
        if (this == THROWING_FIX || throwOnQuery) {
            throw new IllegalStateException("simulated VI config failure");
        }
        return ACTIVE.getOrDefault(this, false);
    }
}
