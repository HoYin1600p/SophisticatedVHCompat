package dev.hoyin1600p.sophisticated_vh_compat.mixin;

import java.util.Map;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.p3pp3rf1y.sophisticatedstorage.upgrades.compression.CompressionInventoryPart", remap = false)
public abstract class CompressionSlotLimitMixin {
    @Shadow @Final private InventoryHandler parent;

    @Inject(method = "getSlotDefinitions", at = @At("RETURN"))
    private void svhc$clampUnsetSlotLimits(Item firstItem, int lastSlot, Map<Integer, ItemStack> existingStacks,
            CallbackInfoReturnable<Map<Integer, CompressionSlotDefinitionAccessor>> cir) {
        Map<Integer, CompressionSlotDefinitionAccessor> definitions = cir.getReturnValue();
        if (definitions == null) {
            return;
        }
        for (CompressionSlotDefinitionAccessor definition : definitions.values()) {
            if (definition.sophisticatedVhCompat$isAccessible() && definition.sophisticatedVhCompat$getSlotLimit() < 0) {
                definition.sophisticatedVhCompat$setSlotLimit(
                        parent.getBaseStackLimit(new ItemStack(definition.sophisticatedVhCompat$getItem())));
            }
        }
    }
}
