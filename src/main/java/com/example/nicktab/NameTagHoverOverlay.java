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
            bans, mutes, ping, System.nanoTime()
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

        if (hovered != null) {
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
        Vec3 top = projectVertical(minecraft, target.anchor(), up, 0.12D, scaleX, scaleY);
        Vec3 bottom = projectVertical(minecraft, target.anchor(), up, -0.12D, scaleX, scaleY);

        if (!validProjection(banLeft) || !validProjection(banRight)
                || !validProjection(muteLeft) || !validProjection(muteRight)
                || !validProjection(top) || !validProjection(bottom)) {
            return null;
        }

        double minY = Math.min(top.y, bottom.y) - 2.0D;
        double maxY = Math.max(top.y, bottom.y) + 2.0D;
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
        List<String> reasons = new ArrayList<>();
        for (PunishLog.Punishment punishment : PunishLog.punishmentsFor(hovered.target().nick())) {
            if (hovered.mute() ? !punishment.isMute() : !punishment.isBan()) continue;
            String reason = formatReason(punishment.reason);
            if (!reason.isBlank() && !reasons.contains(reason)) reasons.add(reason);
        }

        String title = hovered.mute() ? "Причины мутов" : "Причины банов";
        if (reasons.isEmpty()) reasons.add(hovered.mute() ? "Мутов нет" : "Банов нет");

        int visibleCount = Math.min(reasons.size(), 6);
        List<String> lines = new ArrayList<>();
        lines.add(title + ":");
        for (int i = 0; i < visibleCount; i++) {
            lines.add("• " + trimLine(reasons.get(i), 42));
        }
        if (reasons.size() > visibleCount) {
            lines.add("и ещё " + (reasons.size() - visibleCount));
        }

        int width = 0;
        for (String line : lines) width = Math.max(width, minecraft.font.width(line));
        width = Math.min(280, width) + 12;
        int height = lines.size() * 10 + 8;
        int x = (int) Math.round(hovered.centerX() - width / 2.0D);
        int y = (int) Math.round(hovered.topY() - height - 5.0D);

        x = Math.max(3, Math.min(graphics.guiWidth() - width - 3, x));
        if (y < 3) y = Math.min(graphics.guiHeight() - height - 3,
            (int) Math.round(hovered.topY() + 12.0D));

        graphics.fill(x, y, x + width, y + height, 0xE9161924);
        graphics.fill(x, y, x + width, y + 1, 0xFFB98AFF);
        for (int i = 0; i < lines.size(); i++) {
            int color = i == 0 ? 0xFFFFB98A : 0xFFE7EAF0;
            graphics.text(
                minecraft.font, Component.literal(lines.get(i)),
                x + 6, y + 5 + i * 10, color
            );
        }
    }

    private static String formatReason(String rawReason) {
        if (rawReason == null || rawReason.isBlank()) return "Причина не указана";
        String reason = rawReason.trim();
        Matcher matcher = RULE_NUMBER.matcher(reason);
        if (!matcher.matches()) return reason;

        String number = matcher.group(1);
        String inlineDescription = matcher.group(2);
        String description = inlineDescription == null || inlineDescription.isBlank()
            ? ServerRules.ruleDescription(number)
            : inlineDescription.trim();
        return description.isBlank() ? number : number + " — " + description;
    }

    private static String trimLine(String value, int maxLength) {
        if (value.length() <= maxLength) return value;
        return value.substring(0, maxLength - 1) + "…";
    }
}
