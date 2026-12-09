package dev.hoyin1600p.sophisticated_vh_compat.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.hoyin1600p.sophisticated_vh_compat.mixin.BarrelDisplayRendererMixin;
import dev.hoyin1600p.sophisticated_vh_compat.mixin.SophisticatedStorageLimitedBarrelClientInteractionMixin;
import dev.hoyin1600p.sophisticated_vh_compat.mixin.SophisticatedVHCompatMixinPlugin;
import iskallia.vaultintegrations.storage.StorageFix;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.util.Arrays;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.p3pp3rf1y.sophisticatedstorage.block.BarrelBlockEntity;
import net.p3pp3rf1y.sophisticatedstorage.block.LimitedBarrelBlock;
import net.p3pp3rf1y.sophisticatedstorage.block.LimitedBarrelBlockEntity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.service.IClassBytecodeProvider;
import org.spongepowered.asm.service.IMixinService;
import org.spongepowered.asm.service.MixinService;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MixinYieldAndGuardsTest {
    private static final String PREFIX = "dev.hoyin1600p.sophisticated_vh_compat.mixin.";
    private static final String VI_STORAGE_FIX = "iskallia.vaultintegrations.storage.StorageFix";
    private static final String VRO_LIMITED_BARREL_MIXIN =
            "dev.hoyin1600p.vault_render_optimization.mixin.sophisticatedstorage.LimitedBarrelRendererMixin";
    private static final String MENU_TARGET = "net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase";
    private static final String COMPRESSION_TARGET =
            "net.p3pp3rf1y.sophisticatedstorage.upgrades.compression.CompressionInventoryPart";
    private static final String SLOT_TARGET = "net.p3pp3rf1y.sophisticatedcore.common.gui.StorageInventorySlot";
    private static final String RENDERER_TARGET =
            "net.p3pp3rf1y.sophisticatedstorage.client.render.LimitedBarrelRenderer";
    private static final String PART_HANDLER = "net.p3pp3rf1y.sophisticatedcore.inventory.IInventoryPartHandler";

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @AfterEach
    void resetStubs() {
        StorageFix.reset();
    }

    @Test
    void pluginReflectivelyQueriesVaultIntegrationsAndHandlesInactiveErrorsAndAbsence() throws Throwable {
        IMixinService service = mock(IMixinService.class);
        IClassBytecodeProvider bytecode = mock(IClassBytecodeProvider.class);
        when(service.getBytecodeProvider()).thenReturn(bytecode);
        when(bytecode.getClassNode(anyString())).thenReturn(new ClassNode());

        try (MockedStatic<MixinService> mixin = mockStatic(MixinService.class)) {
            mixin.when(MixinService::getService).thenReturn(service);

            // Active VI fixes -> SVHC yields overlapping mixins, keeps non-overlapping ones
            StorageFix.setActive(StorageFix.SOPHISTICATED_HOTBAR_SWAP, true);
            StorageFix.setActive(StorageFix.SOPHISTICATED_COMPRESSION_SLOT_LIMITS, true);
            var activePlugin = new SophisticatedVHCompatMixinPlugin();
            assertFalse(activePlugin.shouldApplyMixin(MENU_TARGET, PREFIX + "StorageContainerMenuHotbarSwapMixin"));
            assertTrue(activePlugin.shouldApplyMixin(MENU_TARGET, PREFIX + "StorageContainerMenuMixin"));
            assertFalse(activePlugin.shouldApplyMixin(COMPRESSION_TARGET, PREFIX + "CompressionSlotLimitMixin"));
            assertFalse(activePlugin.shouldApplyMixin(SLOT_TARGET, PREFIX + "StorageInventorySlotLimitMixin"));
            assertTrue(activePlugin.shouldApplyMixin(COMPRESSION_TARGET, PREFIX + "CompressionInventoryPartMixin"));
            // Backport probe runs at most once per plugin instance
            verify(bytecode, times(1)).getClassNode(PART_HANDLER);

            // Inactive VI fixes -> SVHC applies its own mixins
            StorageFix.reset();
            var inactivePlugin = new SophisticatedVHCompatMixinPlugin();
            assertTrue(inactivePlugin.shouldApplyMixin(MENU_TARGET, PREFIX + "StorageContainerMenuHotbarSwapMixin"));
            assertTrue(inactivePlugin.shouldApplyMixin(COMPRESSION_TARGET, PREFIX + "CompressionSlotLimitMixin"));
            assertTrue(inactivePlugin.shouldApplyMixin(SLOT_TARGET, PREFIX + "StorageInventorySlotLimitMixin"));

            // Throwing VI config query -> fail-open so SVHC keeps its mixins active
            StorageFix.setThrowOnQuery(true);
            var throwingPlugin = new SophisticatedVHCompatMixinPlugin();
            assertTrue(throwingPlugin.shouldApplyMixin(MENU_TARGET, PREFIX + "StorageContainerMenuHotbarSwapMixin"));
            assertTrue(throwingPlugin.shouldApplyMixin(COMPRESSION_TARGET, PREFIX + "CompressionSlotLimitMixin"));

            // Missing enum constant (older VI) -> fail-open
            StorageFix.reset();
            assertFalse((boolean) call(SophisticatedVHCompatMixinPlugin.class, new SophisticatedVHCompatMixinPlugin(),
                    "isVaultIntegrationsFixActive", "NON_EXISTENT_FIX"));

            // VI class absent -> SVHC applies
            when(bytecode.getClassNode(VI_STORAGE_FIX)).thenThrow(new ClassNotFoundException());
            var noViPlugin = new SophisticatedVHCompatMixinPlugin();
            assertTrue(noViPlugin.shouldApplyMixin(MENU_TARGET, PREFIX + "StorageContainerMenuHotbarSwapMixin"));
            assertTrue(noViPlugin.shouldApplyMixin(COMPRESSION_TARGET, PREFIX + "CompressionSlotLimitMixin"));
        }
    }

    @Test
    void pluginYieldsLimitedBarrelRendererOnlyWhenVroSupportsLoadedSophisticatedPair() throws Exception {
        IMixinService service = mock(IMixinService.class);
        IClassBytecodeProvider bytecode = mock(IClassBytecodeProvider.class);
        when(service.getBytecodeProvider()).thenReturn(bytecode);
        when(bytecode.getClassNode(anyString())).thenReturn(new ClassNode());

        try (MockedStatic<MixinService> mixin = mockStatic(MixinService.class)) {
            mixin.when(MixinService::getService).thenReturn(service);

            // Client + VRO present + exact supported pair -> SVHC yields
            var matchingVro = pluginWithEnv(true, Map.of(
                    "sophisticatedstorage", "1.18.2-0.9.8.915",
                    "sophisticatedcore", "1.18.2-0.6.4.604"
            ));
            assertFalse(matchingVro.shouldApplyMixin(RENDERER_TARGET, PREFIX + "LimitedBarrelRendererMixin"));

            // Client + VRO present + unsupported pair -> VRO won't apply, so SVHC must apply
            var mismatchedVro = pluginWithEnv(true, Map.of(
                    "sophisticatedstorage", "1.18.2-0.9.9.999",
                    "sophisticatedcore", "1.18.2-0.6.4.604"
            ));
            assertTrue(mismatchedVro.shouldApplyMixin(RENDERER_TARGET, PREFIX + "LimitedBarrelRendererMixin"));

            // Client + VRO present + missing/failing mod discovery -> SVHC applies
            var missingVersion = pluginWithEnv(true, Map.of());
            assertTrue(missingVersion.shouldApplyMixin(RENDERER_TARGET, PREFIX + "LimitedBarrelRendererMixin"));

            // Non-client dist -> VRO yield returns false
            var serverDist = pluginWithEnv(false, Map.of(
                    "sophisticatedstorage", "1.18.2-0.9.8.915",
                    "sophisticatedcore", "1.18.2-0.6.4.604"
            ));
            assertTrue(serverDist.shouldApplyMixin(RENDERER_TARGET, PREFIX + "LimitedBarrelRendererMixin"));

            // VRO mixin absent -> SVHC applies
            when(bytecode.getClassNode(VRO_LIMITED_BARREL_MIXIN)).thenThrow(new ClassNotFoundException());
            var noVro = pluginWithEnv(true, Map.of(
                    "sophisticatedstorage", "1.18.2-0.9.8.915",
                    "sophisticatedcore", "1.18.2-0.6.4.604"
            ));
            assertTrue(noVro.shouldApplyMixin(RENDERER_TARGET, PREFIX + "LimitedBarrelRendererMixin"));
        }
    }

    @Test
    void barrelDisplayRendererRestoresFlagAfterException() throws Throwable {
        var mixin = mock(BarrelDisplayRendererMixin.class, CALLS_REAL_METHODS);
        BarrelBlockEntity barrel = mock(BarrelBlockEntity.class);
        Field flag = BarrelDisplayRendererMixin.class.getDeclaredField("svhc$barrelDisplay");
        flag.setAccessible(true);

        Operation<Void> failing = args -> {
            try {
                assertTrue(flag.getBoolean(mixin));
            } catch (IllegalAccessException e) {
                throw new AssertionError(e);
            }
            throw new IllegalStateException("render boom");
        };
        assertThrows(IllegalStateException.class, () -> call(BarrelDisplayRendererMixin.class, mixin,
                "svhc$wrapMultipleItems", barrel, null, null, 0, 0, false, failing));
        assertFalse(flag.getBoolean(mixin));
    }

    @Test
    void packedBarrelAndSpectatorModeDoNotRewriteFrontFaceInteraction() throws Throwable {
        BlockPos pos = new BlockPos(1, 2, 3);
        BlockHitResult frontHit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false);

        LimitedBarrelBlock block = mock(LimitedBarrelBlock.class);
        when(block.getFacing(any(BlockState.class))).thenReturn(Direction.NORTH);
        BlockState state = mock(BlockState.class);
        when(state.getBlock()).thenReturn(block);

        LimitedBarrelBlockEntity barrel = mock(LimitedBarrelBlockEntity.class);
        ClientLevel level = mock(ClientLevel.class);
        when(level.getBlockState(pos)).thenReturn(state);
        when(level.getBlockEntity(pos)).thenReturn(barrel);

        LocalPlayer player = mock(LocalPlayer.class);
        when(player.isSecondaryUseActive()).thenReturn(true);
        when(player.getMainHandItem()).thenReturn(ItemStack.EMPTY);

        when(barrel.isPacked()).thenReturn(true);
        assertSame(frontHit, call(SophisticatedStorageLimitedBarrelClientInteractionMixin.class, null,
                "svhc$rewriteLimitedBarrelFrontFace", frontHit, player, level));

        when(barrel.isPacked()).thenReturn(false);
        BlockHitResult rewritten = (BlockHitResult) call(SophisticatedStorageLimitedBarrelClientInteractionMixin.class, null,
                "svhc$rewriteLimitedBarrelFrontFace", frontHit, player, level);
        assertNotSame(frontHit, rewritten);
        assertEquals(Direction.UP, rewritten.getDirection());

        var clientMixin = mock(SophisticatedStorageLimitedBarrelClientInteractionMixin.class, CALLS_REAL_METHODS);
        Field modeField = SophisticatedStorageLimitedBarrelClientInteractionMixin.class.getDeclaredField("localPlayerMode");
        modeField.setAccessible(true);
        modeField.set(clientMixin, GameType.SPECTATOR);
        Field handField = SophisticatedStorageLimitedBarrelClientInteractionMixin.class.getDeclaredField("svhc$limitedBarrelInteractionHand");
        handField.setAccessible(true);
        handField.set(clientMixin, InteractionHand.MAIN_HAND);
        assertSame(frontHit, call(SophisticatedStorageLimitedBarrelClientInteractionMixin.class, clientMixin,
                "svhc$sneakOpenLimitedBarrelFrontFacePacket", frontHit));
    }

    private static SophisticatedVHCompatMixinPlugin pluginWithEnv(boolean clientDist, Map<String, String> versions) {
        return new SophisticatedVHCompatMixinPlugin() {
            @Override
            protected boolean isClientDist() {
                return clientDist;
            }

            @Override
            protected String getLoadedModVersion(String modId) {
                return versions.get(modId);
            }
        };
    }

    private static Object call(Class<?> type, Object instance, String name, Object... args) throws Throwable {
        var method = Arrays.stream(type.getDeclaredMethods()).filter(m -> m.getName().equals(name)).findFirst().orElseThrow();
        method.setAccessible(true);
        try {
            return method.invoke(instance, args);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }
}
