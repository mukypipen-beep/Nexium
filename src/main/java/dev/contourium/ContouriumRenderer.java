package dev.contourium;

import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class ContouriumRenderer {
    private ContouriumRenderer() {}

    public static void register() {
        net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, state) -> {
            if (!ContouriumConfig.enabled || state == null) return true;

            VoxelShape shape = state.shape();
            if (shape == null || shape.isEmpty()) return false;

            CameraRenderState camera = context.levelState().cameraRenderState;
            if (camera == null) return false;

            var blockPos = state.pos();
            long now = System.currentTimeMillis();
            int color = ContouriumConfig.argb(now);
            int glowAlpha = Math.max(10, ((color >>> 24) * 32) / 100);
            int glowColor = (glowAlpha << 24) | (color & 0x00FFFFFF);
            float width = ContouriumConfig.width;

            DrawableGizmoPrimitives lines = new DrawableGizmoPrimitives();
            shape.forAllEdges((x1, y1, z1, x2, y2, z2) -> {
                Vec3 start = new Vec3(blockPos.getX() + x1, blockPos.getY() + y1, blockPos.getZ() + z1);
                Vec3 end = new Vec3(blockPos.getX() + x2, blockPos.getY() + y2, blockPos.getZ() + z2);
                lines.addLine(start, end, glowColor, Math.min(20.0f, width * 2.2f));
                lines.addLine(start, end, color, width);
            });

            // onTop=true is the renderer's explicit depth-bypass path for the x-ray option.
            lines.submit(context.submitNodeCollector(), camera, ContouriumConfig.xray);
            return false;
        });
    }
}
