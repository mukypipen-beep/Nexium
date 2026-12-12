package dev.contourium;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class ContouriumRenderer {
    private ContouriumRenderer() {}

    public static void register() {
        LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, state) -> {
            if (!ContouriumConfig.enabled || state == null) return true;

            VoxelShape shape = state.shape();
            if (shape == null || shape.isEmpty()) return false;

            Vec3 camera = context.levelState().cameraRenderState.pos;
            if (camera == null) return false;

            var pos = state.pos();
            var pose = context.poseStack();
            pose.pushPose();
            pose.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);

            long now = System.currentTimeMillis();
            int color = ContouriumConfig.argb(now);
            int glowAlpha = Math.max(10, ((color >>> 24) * 32) / 100);
            int glow = (glowAlpha << 24) | (color & 0x00FFFFFF);
            var renderType = ContouriumConfig.xray
                    ? RenderTypes.linesTranslucentNoDepthWrite()
                    : RenderTypes.lines();

            context.submitNodeCollector().submitShapeOutline(
                    pose, shape, renderType, glow,
                    Math.min(20.0f, ContouriumConfig.width * 2.2f),
                    ContouriumConfig.xray
            );
            context.submitNodeCollector().submitShapeOutline(
                    pose, shape, renderType, color,
                    ContouriumConfig.width,
                    ContouriumConfig.xray
            );

            pose.popPose();
            return false;
        });
    }
}
