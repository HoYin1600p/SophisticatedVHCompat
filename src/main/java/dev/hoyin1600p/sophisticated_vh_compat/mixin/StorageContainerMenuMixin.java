package dev.hoyin1600p.sophisticated_vh_compat.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.function.Supplier;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = StorageContainerMenuBase.class, remap = false)
public abstract class StorageContainerMenuMixin {
    @Shadow protected abstract boolean isUpgradeSettingsSlot(int index);

    @WrapMethod(method = "triggerSlotListeners")
    private void svhc$notifySharedUpgrade(int index, ItemStack stack, Supplier<ItemStack> copy,
            NonNullList<ItemStack> lastSlots, int offset, Operation<Void> original) {
        boolean changed = !ItemStack.matches(lastSlots.get(index), stack);
        original.call(index, stack, copy, lastSlots, offset);
        if (changed && isUpgradeSettingsSlot(index + offset)) {
            ((StorageContainerMenuBase<?>) (Object) this).getSlot(index + offset).setChanged();
        }
    }

    @Inject(method = {"sendSlotUpdates", "setSlotStackToUpdate"}, at = @At("HEAD"), cancellable = true)
    private void svhc$useContainerSynchronization(CallbackInfo ci) {
        ci.cancel();
    }
}
