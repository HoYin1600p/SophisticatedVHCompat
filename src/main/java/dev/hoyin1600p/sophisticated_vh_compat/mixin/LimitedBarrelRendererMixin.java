package dev.hoyin1600p.sophisticated_vh_compat.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.hoyin1600p.sophisticated_vh_compat.compat.BarrelRenderCompat;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;
import net.p3pp3rf1y.sophisticatedstorage.block.LimitedBarrelBlockEntity;
import net.p3pp3rf1y.sophisticatedstorage.block.VerticalFacing;
import net.p3pp3rf1y.sophisticatedstorage.client.render.LimitedBarrelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.p3pp3rf1y.sophisticatedstorage.client.render.LimitedBarrelRenderer", remap = false)
public abstract class LimitedBarrelRendererMixin {
    @Inject(method = "renderItemCounts", at = @At("HEAD"), cancellable = true)
    private void svhc$renderCounts(LimitedBarrelBlockEntity barrel, PoseStack pose, MultiBufferSource buffers,
            int light, boolean flat, Direction facing, VerticalFacing verticalFacing, CallbackInfo ci) {
        BarrelRenderCompat.renderItemCounts(barrel, pose, buffers, light, flat, facing, verticalFacing);
        ci.cancel();
    }

    @Inject(method = "renderFillLevels", at = @At("HEAD"), cancellable = true)
    private void svhc$renderFillLevels(LimitedBarrelBlockEntity barrel, PoseStack pose, MultiBufferSource buffers,
            int light, int overlay, CallbackInfo ci) {
        boolean holdsToggleTool = ((LimitedBarrelRenderer) (Object) this).holdsToolInToggleFillLevelDisplay();
        BarrelRenderCompat.renderFillLevels(barrel, pose, buffers, light, overlay, holdsToggleTool);
        ci.cancel();
    }
}
