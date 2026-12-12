package com.example.nicktab;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class NameTagHoverOverlay {
    private static final long TARGET_LIFETIME_NANOS = 250_000_000L;
    private static final double NAME_TAG_SCALE = 0.025D;
    private static final Map<UUID, Target> TARGETS = new ConcurrentHashMap<>();
    private static final Pattern RULE_NUMBER = Pattern.compile("^\\s*(\\d+(?:\\.\\d+)+)(?:\\s*[-:]\\s*(.*))?\\s*$");

    private record Target(
        UUID id,
        String nick,
        Vec3 anchor,
        int bans,
        int mutes,
        int ping,
        Vec3 playerPosition,
        long updatedAt
    ) {
    }

    private record Hovered(Target target, boolean mute, double centerX, double topY) {
    }

    private NameTagHoverOverlay() {
    }

    public static void track(Player player, double x, double y, double z,
                             Vec3 attachment, float height, int bans, int mutes, int ping) {
        Vec3 offset = attachment == null
            ? new Vec3(0.0D, height + 0.5D, 0.0D)
            : attachment;
        Vec3 anchor = new Vec3(x, y, z).add(offset);
        TARGETS.put(player.getUUID(), new Target(
            player.getUUID(), player.getGameProfile().name(), anchor,
            bans, mutes, ping, new Vec3(x, y, z), System.nanoTime()
        ));
    }

    public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!ModSettings.isEnabled() || !ModSettings.isPlayerInfoAboveNameEnabled()
                || minecraft.level == null || minecraft.player == null
                || minecraft.gui.screen() != null) {
            TARGETS.clear();
            return;
        }

        long now = System.nanoTime();
        TARGETS.entrySet().removeIf(entry ->
            now - entry.getValue().updatedAt() > TARGET_LIFETIME_NANOS
        );
        if (TARGETS.isEmpty()) return;

        double guiScaleX = graphics.guiWidth() / (double) minecraft.getWindow().getWidth();
        double guiScaleY = graphics.guiHeight() / (double) minecraft.getWindow().getHeight();
        // In-game the mouse cursor is normally hidden. The player aims with
        // the crosshair, so hit-testing must use the center of the HUD rather
        // than the OS mouse position.
        double mouseX = graphics.guiWidth() / 2.0D;
        double mouseY = graphics.guiHeight() / 2.0D;

        var camera = minecraft.gameRenderer.mainCamera();
        Vector3f right = new Vector3f(1.0F, 0.0F, 0.0F).rotate(camera.rotation());
        Vector3f up = new Vector3f(0.0F, 1.0F, 0.0F).rotate(camera.rotation());

        List<Target> targets = new ArrayList<>(TARGETS.values());
        targets.sort(Comparator.comparingDouble(target ->
            target.anchor().distanceToSqr(camera.position())
        ));

        Hovered hovered = null;
        for (Target target : targets) {
            Hovered candidate = hitTest(
                minecraft, target, right, up, mouseX, mouseY, guiScaleX, guiScaleY
            );
            if (candidate != null) {
                hovered = candidate;
                break;
            }
        }

        if (hovered != null && ModSettings.isPunishmentHoverEnabled()
                && minecraft.player.position().distanceToSqr(hovered.target().playerPosition()) <= 9.0D) {
            drawTooltip(graphics, minecraft, hovered);
        }
    }

    private static Hovered hitTest(
        Minecraft minecraft,
        Target target,
        Vector3f right,
        Vector3f up,
        double mouseX,
        double mouseY,
        double scaleX,
        double scaleY
    ) {
        String banText = "b-" + target.bans();
        String muteText = "m-" + target.mutes();
        int banWidth = minecraft.font.width(banText);
        int separatorWidth = minecraft.font.width("|");
        int muteWidth = minecraft.font.width(muteText);
        int fullWidth = banWidth + separatorWidth + muteWidth
            + separatorWidth + minecraft.font.width(target.ping() + " ms");

        double leftOffset = -fullWidth / 2.0D;
        double banStart = leftOffset;
        double banEnd = banStart + banWidth;
        double muteStart = banEnd + separatorWidth;
        double muteEnd = muteStart + muteWidth;

        Vec3 banLeft = project(minecraft, target.anchor(), right, banStart, scaleX, scaleY);
        Vec3 banRight = project(minecraft, target.anchor(), right, banEnd, scaleX, scaleY);
        Vec3 muteLeft = project(minecraft, target.anchor(), right, muteStart, scaleX, scaleY);
        Vec3 muteRight = project(minecraft, target.anchor(), right, muteEnd, scaleX, scaleY);
        // The first custom name-tag row (b-... | m-... | ping) is rendered
        // above the player's nickname. Keep the hit area on that row rather
        // than around the entity's head.
        // Shift the hit area upward so the crosshair aligns with the stats row,
        // not the nickname underneath it.
        // The label is rendered with Minecraft's 9-pixel font at the standard
        // 0.025 name-tag scale. Use its actual row height plus one pixel of
        // tolerance on each edge instead of arbitrary world-space offsets.
        double rowHalfHeight = (9.0D / 2.0D) * NAME_TAG_SCALE;
        // Extend the upper edge by 2 rendered pixels and raise the lower
        // edge by 3 rendered pixels to keep the nickname row outside the hitbox.
        Vec3 top = projectVertical(
            minecraft, target.anchor(), up,
            0.5D + rowHalfHeight + 2.0D * NAME_TAG_SCALE, scaleX, scaleY
        );
        Vec3 bottom = projectVertical(
            minecraft, target.anchor(), up,
            0.5D - rowHalfHeight + 3.0D * NAME_TAG_SCALE, scaleX, scaleY
        );

        if (!validProjection(banLeft) || !validProjection(banRight)
                || !validProjection(muteLeft) || !validProjection(muteRight)
                || !validProjection(top) || !validProjection(bottom)) {
            return null;
        }

        // Match the hit area to the exact vertical bounds of the stats row.
        // Do not extend it into the nickname row below.
        double minY = Math.min(top.y, bottom.y);
        double maxY = Math.max(top.y, bottom.y);
        if (mouseY < minY || mouseY > maxY) return null;

        double banMin = Math.min(banLeft.x, banRight.x) - 1.0D;
        double banMax = Math.max(banLeft.x, banRight.x) + 1.0D;
        if (mouseX >= banMin && mouseX <= banMax) {
            return new Hovered(target, false,
                (banLeft.x + banRight.x) / 2.0D, minY);
        }

        double muteMin = Math.min(muteLeft.x, muteRight.x) - 1.0D;
        double muteMax = Math.max(muteLeft.x, muteRight.x) + 1.0D;
        if (mouseX >= muteMin && mouseX <= muteMax) {
            return new Hovered(target, true,
                (muteLeft.x + muteRight.x) / 2.0D, minY);
        }

        return null;
    }

    private static Vec3 project(
        Minecraft minecraft, Vec3 anchor, Vector3f right, double localPixels,
        double scaleX, double scaleY
    ) {
        Vec3 point = anchor.add(
            right.x * localPixels * NAME_TAG_SCALE,
            right.y * localPixels * NAME_TAG_SCALE,
            right.z * localPixels * NAME_TAG_SCALE
        );
        return toGui(minecraft.gameRenderer.projectPointToScreen(point), scaleX, scaleY);
    }

    private static Vec3 projectVertical(
        Minecraft minecraft, Vec3 anchor, Vector3f up, double offset,
        double scaleX, double scaleY
    ) {
        Vec3 point = anchor.add(up.x * offset, up.y * offset, up.z * offset);
        return toGui(minecraft.gameRenderer.projectPointToScreen(point), scaleX, scaleY);
    }

    private static Vec3 toGui(Vec3 point, double scaleX, double scaleY) {
        if (point == null) return null;

        // projectPointToScreen returns normalized device coordinates:
        // X/Y are in [-1, 1], with positive Y pointing upward. Convert them
        // to GUI pixel coordinates before comparing them with the HUD center.
        Minecraft minecraft = Minecraft.getInstance();
        double screenWidth = minecraft.getWindow().getWidth() * scaleX;
        double screenHeight = minecraft.getWindow().getHeight() * scaleY;
        double guiX = (point.x + 1.0D) * 0.5D * screenWidth;
        double guiY = (1.0D - point.y) * 0.5D * screenHeight;
        return new Vec3(guiX, guiY, point.z);
    }

    private static boolean validProjection(Vec3 point) {
        return point != null && Double.isFinite(point.x) && Double.isFinite(point.y)
            && point.z >= 0.0D && point.z <= 1.0D;
    }

    private static void drawTooltip(
        GuiGraphicsExtractor graphics, Minecraft minecraft, Hovered hovered
    ) {
        Map<String, Integer> ruleCounts = new java.util.LinkedHashMap<>();
        for (PunishLog.Punishment punishment : PunishLog.punishmentsFor(hovered.target().nick())) {
            if (hovered.mute() ? !punishment.isMute() : !punishment.isBan()) continue;
            String rule = formatReason(punishment.reason);
            if (!rule.isBlank()) ruleCounts.merge(rule, 1, Integer::sum);
        }

        if (ruleCounts.isEmpty()) return;

        List<Component> lines = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : ruleCounts.entrySet()) {
            String label = entry.getKey();
            if (entry.getValue() > 1) label += " ×" + entry.getValue();
            lines.add(Component.literal(label).withStyle(net.minecraft.ChatFormatting.BOLD));
            if (lines.size() >= 6) break;
        }

        // Draw at integer scale: fractional scaling made glyphs look uneven
        // and caused one-pixel alignment differences between lines.
        int width = 0;
        for (Component line : lines) {
            width = Math.max(width, minecraft.font.width(line));
        }
        width += 12;
        int lineHeight = 12;
        int height = lines.size() * lineHeight + 8;
        int x = (int) Math.round(hovered.centerX() - width / 2.0D);
        int y = (int) Math.round(hovered.topY() - height - 10.0D);

        x = Math.max(3, Math.min(graphics.guiWidth() - width - 3, x));
        y = Math.max(3, Math.min(graphics.guiHeight() - height - 3, y));

        graphics.fill(x, y, x + width, y + height, 0xE9161924);
        graphics.fill(x, y, x + width, y + 1, 0xFFB98AFF);
        for (int i = 0; i < lines.size(); i++) {
            graphics.text(
                minecraft.font, lines.get(i),
                x + 6, y + 4 + i * lineHeight, 0xFFE7EAF0
            );
        }
    }

    private static String formatReason(String rawReason) {
        if (rawReason == null || rawReason.isBlank()) return "";
        Matcher matcher = RULE_NUMBER.matcher(rawReason.trim());
        return matcher.matches() ? matcher.group(1) : "";
    }

    private static String trimLine(String value, int maxLength) {
        if (value.length() <= maxLength) return value;
        return value.substring(0, maxLength - 1) + "…";
    }
}
