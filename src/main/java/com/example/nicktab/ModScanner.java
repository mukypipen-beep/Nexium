package com.example.nicktab;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/** Reads mod ids, names and jar file names from this computer and compares them with the banned list. */
public final class ModScanner {
    public record Hit(int category, String name, String source) { }

    private static final Set<String> EXACT_ONLY = Set.of("esp", "neat", "reap");

    private static final String[] CATEGORY_A = {
        "xray", "autocrystal", "anchoraura", "baritone", "fabaritone", "freecam", "cmdcam",
        "cheststealer", "inventorytotem", "autototem", "smarttotem", "autobuy", "autosell",
        "autocasino", "autodisconnect", "autolog", "autoleave", "diamondgen", "basefinder",
        "truesight", "antiinvis", "elytraautopilot", "seedcracker", "scaffold", "tracers", "esp",
        "playeresp", "playerspotlight", "friendhighlighter", "reentityoutline", "killaura",
        "autoattack", "cleancut", "autoaim", "autoclicker", "automining", "autofish",
        "cheatutils", "topkaautobuy", "xorekautobuy", "xorekmyst"
    };

    private static final String[] CATEGORY_B = {
        "neat", "accurateblockplacement", "fasterblockplacement", "effortlessbuilding",
        "inventorymove", "invmove", "movementingui", "mobhealthbar", "healthbarplus", "betterpvp",
        "chunkanimator", "badlion", "featherlauncher", "schematica", "litematica", "worldedit",
        "advancedcompass", "removeblindness", "nodarknesseffect", "removewardeneffect", "tweakeroo",
        "freelook", "perspectivemod", "isometricrender", "flashback", "worlddownloader",
        "replantingcrops", "autoharvest", "reap", "auchelper", "chesttracker", "donutauction",
        "funtimeahhelper", "inventorycontroltweaks", "foodslot", "quickstack", "itemswap",
        "autotool", "inventoryprofilesnext", "blockentitytooltip", "cooldownshud", "usetracker",
        "donthitteammates", "dontheatteammates", "autojumpreset", "fireworkhelper"
    };

    private ModScanner() {
    }

    public static List<Hit> scan() {
        Map<String, Hit> found = new LinkedHashMap<>();

        for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
            String id = mod.getMetadata().getId();
            String name = mod.getMetadata().getName();
            check(found, id, name == null || name.isBlank() ? id : name, id);
            if (name != null && !name.isBlank()) {
                check(found, name, name, id);
            }
        }

        Path modsDir = FabricLoader.getInstance().getGameDir().resolve("mods");
        if (Files.isDirectory(modsDir)) {
            try (Stream<Path> files = Files.list(modsDir)) {
                files.forEach(path -> {
                    String file = path.getFileName().toString();
                    if (file.toLowerCase(Locale.ROOT).endsWith(".jar")) {
                        check(found, file, file, file);
                    }
                });
            } catch (IOException ignored) {
                // the folder cannot be read: report only the loaded mods
            }
        }
        return new ArrayList<>(found.values());
    }

    private static void check(Map<String, Hit> found, String candidate, String display, String source) {
        String normalized = normalize(candidate);
        int category = categoryOf(normalized);
        if (category == 0) {
            return;
        }
        String key = category + ":" + normalize(display);
        found.putIfAbsent(key, new Hit(category, display, source));
    }

    private static int categoryOf(String normalized) {
        if (matches(normalized, CATEGORY_A)) {
            return 1;
        }
        if (matches(normalized, CATEGORY_B)) {
            return 2;
        }
        return 0;
    }

    private static boolean matches(String normalized, String[] keywords) {
        for (String keyword : keywords) {
            if (EXACT_ONLY.contains(keyword) ? normalized.equals(keyword) : normalized.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private static String normalize(String value) {
        String lower = value.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".jar")) {
            lower = lower.substring(0, lower.length() - 4);
        }
        return lower.replaceAll("[^a-z0-9]", "");
    }
}