package dev.contourium;

import java.util.HashSet;
import java.util.Set;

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
            Set<Vec3> corners = new HashSet<>();
            shape.forAllEdges((x1, y1, z1, x2, y2, z2) -> {
                Vec3 start = new Vec3(blockPos.getX() + x1, blockPos.getY() + y1, blockPos.getZ() + z1);
                Vec3 end = new Vec3(blockPos.getX() + x2, blockPos.getY() + y2, blockPos.getZ() + z2);
                corners.add(start);
                corners.add(end);
                lines.addLine(start, end, glowColor, Math.min(40.0f, width * 2.2f));
                lines.addLine(start, end, color, width);
            });

            // Round endpoint caps overlap at shared vertices, preventing visible gaps at thick-line corners.
            float capSize = width * 1.08f;
            float glowCapSize = Math.min(40.0f, width * 2.35f);
            for (Vec3 corner : corners) {
                lines.addPoint(corner, glowColor, glowCapSize);
                lines.addPoint(corner, color, capSize);
            }

            lines.submit(context.submitNodeCollector(), camera, ContouriumConfig.xray);
            return false;
        });
    }
}
