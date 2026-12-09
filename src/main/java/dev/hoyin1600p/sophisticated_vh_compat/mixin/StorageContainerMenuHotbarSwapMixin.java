package dev.hoyin1600p.sophisticated_vh_compat.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = StorageContainerMenuBase.class, remap = false)
public abstract class StorageContainerMenuHotbarSwapMixin {
    @WrapOperation(method = "doClick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/Slot;getItem()Lnet/minecraft/world/item/ItemStack;", remap = true), remap = true)
    private ItemStack svhc$detachHotbarSelection(Slot slot, Operation<ItemStack> original,
            @Local(argsOnly = true) ClickType clickType, @Share("hotbarSelection") LocalRef<ItemStack> selection) {
        ItemStack stack = original.call(slot);
        if (clickType == ClickType.SWAP) {
            stack = stack.copy();
            selection.set(stack);
        }
        return stack;
    }

    @WrapOperation(method = "doClick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/Slot;setChanged()V", remap = true), remap = true)
    private void svhc$writeSplitSelection(Slot slot, Operation<Void> original,
            @Local(argsOnly = true) ClickType clickType, @Share("hotbarSelection") LocalRef<ItemStack> selection) {
        if (clickType == ClickType.SWAP && selection.get() != null) {
            // The native hotbar branch split our detached stack; persist its remainder.
            slot.set(selection.get());
        } else {
            original.call(slot);
        }
    }
}
