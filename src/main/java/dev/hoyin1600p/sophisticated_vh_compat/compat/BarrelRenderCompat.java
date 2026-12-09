package dev.hoyin1600p.sophisticated_vh_compat.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector3f;
import com.mojang.math.Vector4f;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.Material;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.inventory.InventoryMenu;
import net.p3pp3rf1y.sophisticatedcore.util.CountAbbreviator;
import net.p3pp3rf1y.sophisticatedstorage.SophisticatedStorage;
import net.p3pp3rf1y.sophisticatedstorage.block.LimitedBarrelBlockEntity;
import net.p3pp3rf1y.sophisticatedstorage.block.VerticalFacing;
import net.p3pp3rf1y.sophisticatedstorage.client.render.DisplayItemRenderer;

import static net.minecraft.client.Minecraft.UNIFORM_FONT;

public final class BarrelRenderCompat {
    public static final Material FILL_INDICATORS_TEXTURE = new Material(InventoryMenu.BLOCK_ATLAS, SophisticatedStorage.getRL("entity/fill_indicators"));
    private static final float MULTIPLE_ITEMS_FONT_SCALE = 1 / 96f;
    private static final float SINGLE_ITEM_FONT_SCALE = 1 / 48f;
    private static final float BAR_OFFSET = 1 / 16f / 5f;
    private static final float BAR_WIDTH = 3 / 16f / 5f;
    private static final Style COUNT_DISPLAY_STYLE = Style.EMPTY.withFont(UNIFORM_FONT).withBold(true);
    private static final int MAX_LABELS = 4096;
    private static final Long2ObjectLinkedOpenHashMap<CountLabel> COUNT_LABELS = new Long2ObjectLinkedOpenHashMap<>();
    private static final ThreadLocal<Vector4f> SCRATCH_POSITION = ThreadLocal.withInitial(Vector4f::new);
    private static final ThreadLocal<Vector3f> SCRATCH_NORMAL = ThreadLocal.withInitial(Vector3f::new);
    private static Font cachedFont;

    private BarrelRenderCompat() {}

    public static void renderItemCounts(LimitedBarrelBlockEntity blockEntity, PoseStack poseStack, MultiBufferSource bufferSource,
            int packedLight, boolean flatTop, Direction horizontalFacing, VerticalFacing verticalFacing) {
        if (!blockEntity.shouldShowCounts()) {
            return;
        }

        poseStack.pushPose();
        poseStack.translate(0.5, 0.5, 0.5);
        poseStack.mulPose(DisplayItemRenderer.getNorthBasedRotation(horizontalFacing.getOpposite()));
        if (verticalFacing != VerticalFacing.NO) {
            poseStack.mulPose(DisplayItemRenderer.getNorthBasedRotation(verticalFacing.getDirection().getOpposite()));
        }
        poseStack.translate(0.5, -0.5, 0.5);

        List<Integer> slotCounts = blockEntity.getSlotCounts();
        int slots = slotCounts.size();
        float countDisplayYOffset = -(slots == 1 ? 0.25f : 0.11f);
        float scale = slots == 1 ? SINGLE_ITEM_FONT_SCALE : MULTIPLE_ITEMS_FONT_SCALE;
        int maxCharacters = slots == 1 ? 6 : 5;
        double zTranslation = 0.001 - (flatTop ? 0 : 0.75 / 16D);
        Font font = Minecraft.getInstance().font;

        for (int displayItemIndex = 0; displayItemIndex < slots; displayItemIndex++) {
            int count = slotCounts.get(displayItemIndex);
            if (count <= 0) {
                continue;
            }

            CountLabel label = getCountLabel(font, count, maxCharacters);
            Vector3f frontOffset = DisplayItemRenderer.getDisplayItemIndexFrontOffset(displayItemIndex, slots);
            poseStack.pushPose();
            poseStack.translate(-frontOffset.x(), frontOffset.y() + countDisplayYOffset, zTranslation);
            poseStack.scale(scale, -scale, scale);
            poseStack.translate(-label.width() / 2f, 0, 0);
            int color = blockEntity.getSlotColor(displayItemIndex);
            Matrix4f pose = poseStack.last().pose();
            if (label.mesh() != null) {
                label.mesh().render(pose, bufferSource, color, packedLight);
            } else {
                font.drawInBatch(label.text(), 0, 0, color, false, pose, bufferSource, false, 0, packedLight);
            }
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    public static void clearCountCache() {
        COUNT_LABELS.clear();
        cachedFont = null;
    }

    static CountLabel getCountLabel(Font font, int count, int maxCharacters) {
        if (cachedFont != font) {
            clearCountCache();
            cachedFont = font;
        }
        long key = ((long) maxCharacters << 32) | (count & 0xFFFFFFFFL);
        CountLabel label = COUNT_LABELS.getAndMoveToFirst(key);
        if (label != null) {
            return label;
        }
        FormattedCharSequence text = new TextComponent(CountAbbreviator.abbreviate(count, maxCharacters))
                .withStyle(COUNT_DISPLAY_STYLE).getVisualOrderText();
        CountGlyphMesh mesh = bakeGlyphMesh(font, text);
        label = new CountLabel(text, font.getSplitter().stringWidth(text), mesh);
        if (COUNT_LABELS.size() >= MAX_LABELS) {
            COUNT_LABELS.removeLast();
        }
        COUNT_LABELS.putAndMoveToFirst(key, label);
        return label;
    }

    @Nullable
    private static CountGlyphMesh bakeGlyphMesh(Font font, FormattedCharSequence text) {
        CountGlyphMesh mesh = new CountGlyphMesh();
        try {
            Matrix4f identity = new Matrix4f();
            identity.setIdentity();
            font.drawInBatch(text, 0.0F, 0.0F, 0xFFFFFFFF, false, identity, mesh, false, 0, 0);
            mesh.freeze();
            return mesh.isEmpty() ? null : mesh;
        } catch (UnsupportedOperationException e) {
            return null;
        }
    }

    public static void renderFillLevels(LimitedBarrelBlockEntity blockEntity, PoseStack poseStack, MultiBufferSource bufferSource,
            int packedLight, int packedOverlay, boolean holdsToggleTool) {
        List<Float> slotFillLevels = blockEntity.getSlotFillLevels();
        int slots = slotFillLevels.size();
        if (slots < 1 || slots > 4) {
            return;
        }

        boolean translucent = !blockEntity.shouldShowFillLevels() && holdsToggleTool;
        VertexConsumer consumer;
        if (translucent) {
            //noinspection resource
            TextureAtlasSprite sprite = FILL_INDICATORS_TEXTURE.sprite();
            consumer = sprite.wrap(bufferSource.getBuffer(RenderType.entityTranslucent(sprite.atlas().location())));
        } else {
            consumer = FILL_INDICATORS_TEXTURE.buffer(bufferSource, RenderType::entityCutoutNoCull);
        }

        Vector4f position = SCRATCH_POSITION.get();
        Vector3f normal = SCRATCH_NORMAL.get();

        poseStack.pushPose();
        poseStack.translate(0.0, 0.0, -0.001);
        switch (slots) {
            case 1 -> renderFillBar(poseStack, consumer, position, normal, packedLight, packedOverlay, slotFillLevels.get(0), 0.0625F, 0.0625F, true, translucent);
            case 2 -> {
                renderFillBar(poseStack, consumer, position, normal, packedLight, packedOverlay, slotFillLevels.get(0), 0.0625F, 0.5625F, false, translucent);
                renderFillBar(poseStack, consumer, position, normal, packedLight, packedOverlay, slotFillLevels.get(1), 0.0625F, 0.0625F, false, translucent);
            }
            case 3 -> {
                renderFillBar(poseStack, consumer, position, normal, packedLight, packedOverlay, slotFillLevels.get(0), 0.0625F, 0.5625F, false, translucent);
                renderFillBar(poseStack, consumer, position, normal, packedLight, packedOverlay, slotFillLevels.get(1), 0.875F, 0.0625F, false, translucent);
                renderFillBar(poseStack, consumer, position, normal, packedLight, packedOverlay, slotFillLevels.get(2), 0.0625F, 0.0625F, false, translucent);
            }
            case 4 -> {
                renderFillBar(poseStack, consumer, position, normal, packedLight, packedOverlay, slotFillLevels.get(0), 0.875F, 0.5625F, false, translucent);
                renderFillBar(poseStack, consumer, position, normal, packedLight, packedOverlay, slotFillLevels.get(1), 0.0625F, 0.5625F, false, translucent);
                renderFillBar(poseStack, consumer, position, normal, packedLight, packedOverlay, slotFillLevels.get(2), 0.875F, 0.0625F, false, translucent);
                renderFillBar(poseStack, consumer, position, normal, packedLight, packedOverlay, slotFillLevels.get(3), 0.0625F, 0.0625F, false, translucent);
            }
        }
        poseStack.popPose();
    }

    static void renderFillBar(PoseStack poseStack, VertexConsumer consumer, Vector4f position, Vector3f normal,
            int packedLight, int packedOverlay, float fillLevel, float x, float y, boolean large, boolean translucent) {
        float clampedFill = Math.max(0.0F, Math.min(1.0F, fillLevel));
        int barHeight = large ? 14 : 6;
        float height = clampedFill * BAR_OFFSET * (barHeight * 5 - 2);
        float minU = large ? 0.0F : 3.0F / 128.0F;
        float maxU = minU + 3.0F / 128.0F;
        float maxV = large ? 68.0F / 128.0F : 28.0F / 128.0F;
        float minV = (1.0F - clampedFill) * maxV;
        float alpha = translucent ? 0.5F : 1.0F;

        poseStack.pushPose();
        poseStack.translate(x + BAR_OFFSET, y + BAR_OFFSET, 0.0);
        PoseStack.Pose pose = poseStack.last();
        normal.set(0.0F, 1.0F, 0.0F);
        normal.transform(pose.normal());
        renderFillVertex(consumer, pose, position, normal, 0.0F, height, maxU, minV, alpha, packedOverlay, packedLight);
        renderFillVertex(consumer, pose, position, normal, 0.0F, 0.0F, maxU, maxV, alpha, packedOverlay, packedLight);
        renderFillVertex(consumer, pose, position, normal, BAR_WIDTH, 0.0F, minU, maxV, alpha, packedOverlay, packedLight);
        renderFillVertex(consumer, pose, position, normal, BAR_WIDTH, height, minU, minV, alpha, packedOverlay, packedLight);
        poseStack.popPose();
    }

    static void renderFillVertex(VertexConsumer consumer, PoseStack.Pose pose, Vector4f position, Vector3f normal,
            float x, float y, float u, float v, float alpha, int packedOverlay, int packedLight) {
        position.set(x, y, 0, 1);
        position.transform(pose.pose());
        consumer.vertex(position.x(), position.y(), position.z());
        consumer.color(1, 1, 1, alpha);
        consumer.uv(u, v);
        consumer.overlayCoords(packedOverlay);
        consumer.uv2(packedLight);
        consumer.normal(normal.x(), normal.y(), normal.z());
        consumer.endVertex();
    }

    record CountLabel(FormattedCharSequence text, float width, @Nullable CountGlyphMesh mesh) {}
}
