package dev.hoyin1600p.sophisticated_vh_compat.mixin;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

public class SophisticatedVHCompatMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String STORAGE_CLASS = "net.p3pp3rf1y.sophisticatedstorage.block.LimitedBarrelBlock";
    private static final String VI_STORAGE_FIX_CLASS = "iskallia.vaultintegrations.storage.StorageFix";
    private static final String VRO_LIMITED_BARREL_MIXIN =
            "dev.hoyin1600p.vault_render_optimization.mixin.sophisticatedstorage.LimitedBarrelRendererMixin";
    private static final String VRO_STORAGE_COMPAT_CLASS =
            "dev.hoyin1600p.vault_render_optimization.client.sophisticatedstorage.SophisticatedStorageCompatibility";

    private Boolean completeBackport;
    private Boolean vroOwnsLimitedBarrelRenderer;
    private final Map<String, Boolean> viFixActiveCache = new HashMap<>();

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (!isClassPresent(targetClassName)) {
            return false;
        }
        if (mixinClassName.endsWith("ControllerBlockEntityBaseMixin")) {
            return true;
        }
        if (mixinClassName.endsWith("SophisticatedStorageLimitedBarrelClientInteractionMixin")
                || mixinClassName.endsWith("PackedBarrelContentsTooltipMixin")
                || mixinClassName.endsWith("StorageContentsTooltipAccessor")) {
            if (!isClassPresent(STORAGE_CLASS)) {
                return false;
            }
        }
        if ((mixinClassName.endsWith("PackedBarrelContentsTooltipMixin")
                || mixinClassName.endsWith("StorageContentsTooltipAccessor"))
                && !isClassPresent("net.p3pp3rf1y.sophisticatedstorage.client.render.ClientStorageContentsTooltip")) {
            return false;
        }
        if (mixinClassName.endsWith("StorageContainerMenuHotbarSwapMixin")
                && isVaultIntegrationsFixActive("SOPHISTICATED_HOTBAR_SWAP")) {
            LOGGER.info("Skipping {} because VaultIntegrations sophisticatedHotbarKeySwap is active", mixinClassName);
            return false;
        }
        if ((mixinClassName.endsWith("CompressionSlotLimitMixin")
                || mixinClassName.endsWith("StorageInventorySlotLimitMixin"))
                && isVaultIntegrationsFixActive("SOPHISTICATED_COMPRESSION_SLOT_LIMITS")) {
            LOGGER.info("Skipping {} because VaultIntegrations sophisticatedCompressionSlotLimits is active", mixinClassName);
            return false;
        }
        if (mixinClassName.endsWith("LimitedBarrelRendererMixin") && isVroLimitedBarrelRendererActive()) {
            return false;
        }
        if (!mixinClassName.endsWith("JeiRemainderPersistenceMixin") && hasCompleteBackport()) {
            LOGGER.debug("Skipping {} because the installed Sophisticated pair already contains the backports", mixinClassName);
            return false;
        }
        return true;
    }

    private boolean hasCompleteBackport() {
        if (completeBackport != null) {
            return completeBackport;
        }
        try {
            ClassNode core = MixinService.getService().getBytecodeProvider()
                    .getClassNode("net.p3pp3rf1y.sophisticatedcore.inventory.IInventoryPartHandler");
            completeBackport = core.methods.stream().anyMatch(method -> method.name.equals("onContentsChanged"))
                    && isClassPresent("net.p3pp3rf1y.sophisticatedstorage.client.render.BarrelDisplayItem");
        } catch (ClassNotFoundException | IOException e) {
            completeBackport = false;
        }
        return completeBackport;
    }

    protected boolean isClientDist() {
        return FMLEnvironment.dist == Dist.CLIENT;
    }

    protected String getLoadedModVersion(String modId) {
        LoadingModList modList = LoadingModList.get();
        if (modList == null) {
            return null;
        }
        var modFile = modList.getModFileById(modId);
        if (modFile == null || modFile.getMods().isEmpty()) {
            return null;
        }
        return modFile.getMods().get(0).getVersion().toString();
    }

    private boolean isVroLimitedBarrelRendererActive() {
        if (vroOwnsLimitedBarrelRenderer != null) {
            return vroOwnsLimitedBarrelRenderer;
        }
        if (!isClientDist()
                || !isClassPresent(VRO_LIMITED_BARREL_MIXIN)
                || !isClassPresent(VRO_STORAGE_COMPAT_CLASS)) {
            vroOwnsLimitedBarrelRenderer = false;
            return false;
        }
        try {
            String storageVersion = getLoadedModVersion("sophisticatedstorage");
            String coreVersion = getLoadedModVersion("sophisticatedcore");
            if (storageVersion == null || coreVersion == null) {
                vroOwnsLimitedBarrelRenderer = false;
                return false;
            }
            Class<?> compatClass = Class.forName(VRO_STORAGE_COMPAT_CLASS, false, getClass().getClassLoader());
            Method supports = compatClass.getMethod("supports", String.class, String.class);
            boolean supported = Boolean.TRUE.equals(supports.invoke(null, storageVersion, coreVersion));
            if (supported) {
                LOGGER.info("Skipping LimitedBarrelRendererMixin because VRO is present and supports Sophisticated Storage {} / Core {}",
                        storageVersion, coreVersion);
            }
            vroOwnsLimitedBarrelRenderer = supported;
            return supported;
        } catch (Throwable t) {
            LOGGER.debug("Could not verify VRO Sophisticated Storage compatibility; keeping SVHC LimitedBarrelRendererMixin active", t);
            vroOwnsLimitedBarrelRenderer = false;
            return false;
        }
    }

    protected boolean isVaultIntegrationsFixActive(String fixEnumName) {
        return viFixActiveCache.computeIfAbsent(fixEnumName, this::queryVaultIntegrationsFixActive);
    }

    private boolean queryVaultIntegrationsFixActive(String fixEnumName) {
        if (!isClassPresent(VI_STORAGE_FIX_CLASS)) {
            return false;
        }
        try {
            Class<?> storageFixClass = Class.forName(VI_STORAGE_FIX_CLASS, false, getClass().getClassLoader());
            Method valueOf = storageFixClass.getMethod("valueOf", String.class);
            Object fix = valueOf.invoke(null, fixEnumName);
            Method isActive = storageFixClass.getMethod("isActive");
            return Boolean.TRUE.equals(isActive.invoke(fix));
        } catch (Throwable t) {
            LOGGER.debug("Could not query VaultIntegrations StorageFix.{}; keeping SVHC mixin active", fixEnumName, t);
            return false;
        }
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    private static boolean isClassPresent(String className) {
        try {
            MixinService.getService().getBytecodeProvider().getClassNode(className);
            return true;
        } catch (ClassNotFoundException | IOException e) {
            return false;
        }
    }
}
