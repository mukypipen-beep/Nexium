package com.example.nicktab.mixin;

import com.example.nicktab.ModSettings;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.entity.item.ItemEntity;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemClusterRenderState;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntityRenderer.class)
public abstract class DroppedItemDisplayMixin {
    private static final Map<ItemEntity, Integer> NEXIUM_RARITY_RAY_TICKS = new WeakHashMap<>();
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void nexium$adjustDroppedItemRenderState(ItemEntity entity, ItemEntityRenderState state,
                                                      float partialTicks, CallbackInfo ci) {
        int rarityMode = ModSettings.getDroppedItemsRarityMode();
        int rarityColor = switch (entity.getItem().getRarity()) {
            case COMMON -> 0;
            case UNCOMMON -> 0xFFFFFF55;
            case RARE -> 0xFF55FFFF;
            case EPIC -> 0xFFFF55FF;
        };
        if (rarityMode == 0 || rarityColor == 0 || !nexium$isVisible(entity)) {
            state.outlineColor = 0;
        } else if (rarityMode == 1) {
            state.outlineColor = rarityColor;
        } else {
            // Ray mode uses a small particle beam from the item's center, not a soft outline.
            state.outlineColor = 0;
            nexium$spawnRarityRay(entity, rarityColor);
        }

        if (!ModSettings.isDroppedItemsFlatEnabled()) {
            return;
        }

        state.ageInTicks = 0.0F;
        // Keep each dropped entity on a stable depth layer while it is moving.
        // Position-based layers changed every tick during falling and caused flicker.
        state.bobOffset = nexium$getAntiZFightOffset(entity.getId());
        // A negative shadow radius is used as a render-state marker for beds.
        // Their block model already has its legs along the vertical Y axis.
        state.shadowRadius = entity.getItem().getItem() instanceof net.minecraft.world.item.BedItem
                ? -1.0F : 0.0F;
        state.shadowPieces.clear();
    }

    private static void nexium$spawnRarityRay(ItemEntity entity, int argbColor) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }

        int tick = entity.tickCount;
        Integer lastTick = NEXIUM_RARITY_RAY_TICKS.get(entity);
        if (lastTick != null && lastTick == tick) {
            return;
        }
        NEXIUM_RARITY_RAY_TICKS.put(entity, tick);

        Vec3 center = entity.getBoundingBox().getCenter();
        int rgb = argbColor & 0x00FFFFFF;
        // A short, narrow trail of colored dust rises from the exact center of the item.
        minecraft.level.addParticle(
                new DustParticleOptions(rgb, 0.38F),
                center.x, center.y, center.z,
                0.0D, 0.028D, 0.0D
        );
    }

    private static boolean nexium$isVisible(ItemEntity entity) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return false;
        }

        Camera camera = minecraft.gameRenderer.mainCamera();
        if (camera == null || !camera.isInitialized()) {
            return false;
        }

        AABB bounds = entity.getBoundingBox();
        if (!camera.getCullFrustum().isVisible(bounds)) {
            return false;
        }

        Vec3 cameraPosition = camera.position();
        Vec3 itemCenter = bounds.getCenter();
        return entity.level().clip(new ClipContext(
                cameraPosition,
                itemCenter,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                entity
        )).getType() == HitResult.Type.MISS;
    }

    @Inject(
        method = "submitMultipleFromCount(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/ItemClusterRenderState;Lnet/minecraft/util/RandomSource;)V",
        at = @At("HEAD")
    )
    private static void nexium$layDroppedItemFlatDefault(PoseStack poseStack,
                                                          SubmitNodeCollector submitNodeCollector,
                                                          int lightCoords,
                                                          ItemClusterRenderState state,
                                                          RandomSource random,
                                                          CallbackInfo ci) {
        if (!ModSettings.isDroppedItemsFlatEnabled()) {
            return;
        }

        // Beds keep their native block-model orientation so their legs point down.
        if (nexium$isBed(state)) {
            nexium$applyBedTransform(poseStack, 0.5F, 0.5625F);
            return;
        }

        // The overload without a model AABB uses vanilla's centered item bounds.
        nexium$applyFlatTransform(poseStack, 0.5F, 0.5625F);
    }

    @Inject(
        method = "submitMultipleFromCount(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/ItemClusterRenderState;Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/phys/AABB;)V",
        at = @At("HEAD")
    )
    private static void nexium$layDroppedItemFlat(PoseStack poseStack,
                                                   SubmitNodeCollector submitNodeCollector,
                                                   int lightCoords,
                                                   ItemClusterRenderState state,
                                                   RandomSource random,
                                                   AABB boundingBox,
                                                   CallbackInfo ci) {
        if (!ModSettings.isDroppedItemsFlatEnabled()) {
            return;
        }

        if (nexium$isBed(state)) {
            // Unlike flat sprites, a bed is a 3D block model: keep Y vertical
            // and place its lowest model point against the ground.
            float targetGroundOffsetY = -((float) boundingBox.minY);
            nexium$applyBedTransform(poseStack, targetGroundOffsetY,
                    targetGroundOffsetY + 0.0625F);
            return;
        }

        // After the 90-degree X rotation, model Z becomes the vertical axis.
        // Use the model's actual Z extent so slabs and custom-shaped items are
        // lifted to the surface instead of being positioned using their old Y extent.
        float targetGroundOffsetY = (float) boundingBox.maxZ;

        nexium$applyFlatTransform(poseStack, targetGroundOffsetY, -((float) boundingBox.minY) + 0.0625F);
    }

    private static boolean nexium$isBed(ItemClusterRenderState state) {
        return state.shadowRadius < 0.0F;
    }

    private static void nexium$applyBedTransform(PoseStack poseStack,
                                                   float targetGroundOffsetY,
                                                   float vanillaMinOffsetY) {
        float vanillaBob = 0.1F;
        poseStack.translate(0.0F,
                targetGroundOffsetY - (vanillaMinOffsetY + vanillaBob) - 0.02F
                        + ModSettings.getDroppedItemsHeightOffset(),
                0.0F);
        // Intentionally no X rotation: the bed's Y axis must remain vertical.
    }

    private static float nexium$getAntiZFightOffset(int entityId) {
        int layer = Math.floorMod(entityId, 12);
        return layer * 0.0015F;
    }

    private static void nexium$applyFlatTransform(PoseStack poseStack,
                                                   float targetGroundOffsetY,
                                                   float vanillaMinOffsetY) {
        float vanillaBob = 0.1F;
        poseStack.translate(0.0F,
                targetGroundOffsetY - (vanillaMinOffsetY + vanillaBob) - 0.02F
                        + ModSettings.getDroppedItemsHeightOffset(),
                0.0F);
        poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
    }
}
