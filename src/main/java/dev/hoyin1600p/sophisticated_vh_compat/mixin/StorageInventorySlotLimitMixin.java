package dev.hoyin1600p.sophisticated_vh_compat.mixin;

import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageInventorySlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(StorageInventorySlot.class)
public abstract class StorageInventorySlotLimitMixin {
    @Inject(method = "getMaxStackSize(Lnet/minecraft/world/item/ItemStack;)I", at = @At("RETURN"), cancellable = true)
    private void svhc$clampNegativeStackLimit(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        if (cir.getReturnValueI() < 0) {
            cir.setReturnValue(0);
        }
    }
}
