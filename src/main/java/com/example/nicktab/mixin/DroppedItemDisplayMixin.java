package com.example.nicktab.mixin;

import com.example.nicktab.ModSettings;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.item.ItemEntity;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
    private static final Map<ItemEntityRenderState, Integer> NEXIUM_RARITY_BEAM_COLORS = new WeakHashMap<>();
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
            NEXIUM_RARITY_BEAM_COLORS.remove(state);
        } else if (rarityMode == 1) {
            state.outlineColor = rarityColor;
            NEXIUM_RARITY_BEAM_COLORS.remove(state);
        } else {
            state.outlineColor = 0;
            NEXIUM_RARITY_BEAM_COLORS.put(state, rarityColor);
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

    @Inject(
        method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
        at = @At("HEAD")
    )
    private void nexium$submitRarityBeam(ItemEntityRenderState state, PoseStack poseStack,
                                          SubmitNodeCollector collector, CameraRenderState camera,
                                          CallbackInfo ci) {
        Integer argb = NEXIUM_RARITY_BEAM_COLORS.get(state);
        if (argb == null) {
            return;
        }

        poseStack.pushPose();
        // ItemEntity's render origin is the ground-level center of the dropped stack.
        // Keep the beam anchored there, without lifting its base above the ground.
        collector.submitCustomGeometry(poseStack, RenderTypes.lightning(),
                (pose, vertices) -> nexium$writeBeamGeometry(pose, vertices, argb));
        poseStack.popPose();
    }

    private static void nexium$writeBeamGeometry(PoseStack.Pose pose, VertexConsumer vertices, int argb) {
        float red = ((argb >>> 16) & 0xFF);
        float green = ((argb >>> 8) & 0xFF);
        float blue = (argb & 0xFF);

        // Preserve the existing beam appearance: soft outer body and narrow bright core.
        nexium$writeBeamPrism(pose, vertices, red, green, blue, 0.0225F, 0.675F, 80, 0);
        nexium$writeBeamPrism(pose, vertices, red, green, blue, 0.007F, 0.675F, 220, 0);

        // The origin sphere alone is fully opaque and filled with the beam's color.
        nexium$writeBeamOriginSphere(pose, vertices, red, green, blue, 0.045F, 255);
    }

    private static void nexium$writeBeamOriginSphere(PoseStack.Pose pose, VertexConsumer vertices,
                                                       float red, float green, float blue,
                                                       float radius, int alpha) {
        final int latitudeSegments = 16;
        final int longitudeSegments = 24;
        final float centerY = radius;

        for (int latitude = 0; latitude < latitudeSegments; latitude++) {
            double lowerPhi = -Math.PI / 2.0D + Math.PI * latitude / latitudeSegments;
            double upperPhi = -Math.PI / 2.0D + Math.PI * (latitude + 1) / latitudeSegments;

            for (int longitude = 0; longitude < longitudeSegments; longitude++) {
                double theta0 = 2.0D * Math.PI * longitude / longitudeSegments;
                double theta1 = 2.0D * Math.PI * (longitude + 1) / longitudeSegments;

                // Emit both windings for every surface patch. This prevents back-face
                // culling from making the camera-facing half of the sphere disappear.
                nexium$beamSphereVertex(pose, vertices, radius, centerY, lowerPhi, theta0,
                        red, green, blue, alpha);
                nexium$beamSphereVertex(pose, vertices, radius, centerY, lowerPhi, theta1,
                        red, green, blue, alpha);
                nexium$beamSphereVertex(pose, vertices, radius, centerY, upperPhi, theta1,
                        red, green, blue, alpha);
                nexium$beamSphereVertex(pose, vertices, radius, centerY, upperPhi, theta0,
                        red, green, blue, alpha);

                // Same quad with reversed winding for the opposite viewing side.
                nexium$beamSphereVertex(pose, vertices, radius, centerY, upperPhi, theta0,
                        red, green, blue, alpha);
                nexium$beamSphereVertex(pose, vertices, radius, centerY, upperPhi, theta1,
                        red, green, blue, alpha);
                nexium$beamSphereVertex(pose, vertices, radius, centerY, lowerPhi, theta1,
                        red, green, blue, alpha);
                nexium$beamSphereVertex(pose, vertices, radius, centerY, lowerPhi, theta0,
                        red, green, blue, alpha);
            }
        }
    }

    private static void nexium$beamSphereVertex(PoseStack.Pose pose, VertexConsumer vertices,
                                                  float radius, float centerY,
                                                  double latitude, double longitude,
                                                  float red, float green, float blue, int alpha) {
        float horizontalRadius = (float) (Math.cos(latitude) * radius);
        float x = (float) (Math.cos(longitude) * horizontalRadius);
        float y = centerY + (float) (Math.sin(latitude) * radius);
        float z = (float) (Math.sin(longitude) * horizontalRadius);
        nexium$beamVertex(pose, vertices, x, y, z, red, green, blue, alpha);
    }

    private static void nexium$writeBeamPrism(PoseStack.Pose pose, VertexConsumer vertices,
                                                float red, float green, float blue,
                                                float radius, float height,
                                                int bottomAlpha, int topAlpha) {
        float[][] corners = {
                {-radius, -radius}, {radius, -radius},
                {radius, radius}, {-radius, radius}
        };

        for (int side = 0; side < 4; side++) {
            float[] a = corners[side];
            float[] b = corners[(side + 1) % 4];

            nexium$beamVertex(pose, vertices, a[0], 0.0F, a[1], red, green, blue, bottomAlpha);
            nexium$beamVertex(pose, vertices, b[0], 0.0F, b[1], red, green, blue, bottomAlpha);
            nexium$beamVertex(pose, vertices, b[0], height, b[1], red, green, blue, topAlpha);
            nexium$beamVertex(pose, vertices, a[0], height, a[1], red, green, blue, topAlpha);
        }
    }

    private static void nexium$beamVertex(PoseStack.Pose pose, VertexConsumer vertices,
                                           float x, float y, float z,
                                           float red, float green, float blue, int alpha) {
        vertices.addVertex(pose, x, y, z)
                .setColor((int) red, (int) green, (int) blue, alpha)
                .setLight(0x00F000F0);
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
