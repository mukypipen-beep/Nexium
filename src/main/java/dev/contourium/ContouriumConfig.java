package dev.contourium;

import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class ContouriumConfig {
    public enum ColorMode { HEX, PALETTE, RAINBOW, GRADIENT }
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("contourium.properties");
    private static final String[] PALETTE_NAMES = {
        "Лазурный", "Небесный", "Синий", "Королевский синий", "Индиго", "Фиолетовый",
        "Сиреневый", "Пурпурный", "Розовый", "Малиновый", "Красный", "Коралловый",
        "Оранжевый", "Янтарный", "Золотой", "Жёлтый", "Лаймовый", "Зелёный",
        "Изумрудный", "Мятный", "Бирюзовый", "Морская волна", "Белый", "Серебряный",
        "Серый", "Графитовый", "Коричневый", "Бронзовый", "Персиковый", "Розовое золото",
        "Ледяной", "Неоново-зелёный"
    };
    private static final String[] PALETTE = {
        "#55D6FF", "#38BDF8", "#2563EB", "#4169E1", "#4F46E5", "#7C3AED",
        "#A78BFA", "#C026D3", "#EC4899", "#E11D48", "#EF4444", "#F87171",
        "#F97316", "#F59E0B", "#FBBF24", "#FDE047", "#A3E635", "#22C55E",
        "#10B981", "#6EE7B7", "#14B8A6", "#0D9488", "#FFFFFF", "#CBD5E1",
        "#94A3B8", "#475569", "#92400E", "#B45309", "#FDBA74", "#F9A8D4",
        "#BAE6FD", "#39FF14"
    };

    public static boolean enabled = true;
    public static boolean xray = false;
    public static boolean pulse = true;
    public static int width = 3;
    public static float opacity = 1.0f;
    public static ColorMode colorMode = ColorMode.PALETTE;
    public static String hexColor = "#55D6FF";
    public static int paletteIndex = 0;
    public static float animationSpeed = 1.0f;

    private ContouriumConfig() {}

    public static void load() {
        if (!Files.exists(FILE)) { save(); return; }
        Properties p = new Properties();
        try (Reader reader = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) {
            p.load(reader);
            enabled = Boolean.parseBoolean(p.getProperty("enabled", "true"));
            xray = Boolean.parseBoolean(p.getProperty("xray", "false"));
            pulse = Boolean.parseBoolean(p.getProperty("pulse", "true"));
            width = clamp(parseInt(p.getProperty("width"), 3), 1, 20);
            opacity = clamp(parseFloat(p.getProperty("opacity"), 1.0f), 0.05f, 1.0f);
            try { colorMode = ColorMode.valueOf(p.getProperty("colorMode", "PALETTE")); }
            catch (IllegalArgumentException ignored) { colorMode = ColorMode.PALETTE; }
            hexColor = normalizeHex(p.getProperty("hexColor", "#55D6FF"));
            paletteIndex = Math.floorMod(parseInt(p.getProperty("paletteIndex"), 0), PALETTE.length);
            animationSpeed = clamp(parseFloat(p.getProperty("animationSpeed"), 1.0f), 0.1f, 5.0f);
        } catch (IOException e) {
            System.err.println("[Contourium] Config read failed: " + e.getMessage());
        }
    }

    public static void save() {
        Properties p = new Properties();
        p.setProperty("enabled", Boolean.toString(enabled));
        p.setProperty("xray", Boolean.toString(xray));
        p.setProperty("pulse", Boolean.toString(pulse));
        p.setProperty("width", Integer.toString(width));
        p.setProperty("opacity", Float.toString(opacity));
        p.setProperty("colorMode", colorMode.name());
        p.setProperty("hexColor", normalizeHex(hexColor));
        p.setProperty("paletteIndex", Integer.toString(paletteIndex));
        p.setProperty("animationSpeed", Float.toString(animationSpeed));
        try {
            Files.createDirectories(FILE.getParent());
            try (Writer writer = Files.newBufferedWriter(FILE, StandardCharsets.UTF_8)) {
                p.store(writer, "Contourium client settings");
            }
        } catch (IOException e) {
            System.err.println("[Contourium] Config save failed: " + e.getMessage());
        }
    }

    public static int color(long timeMs) {
        float hue;
        return switch (colorMode) {
            case PALETTE -> parseColor(PALETTE[paletteIndex]);
            case RAINBOW -> {
                hue = (timeMs * animationSpeed / 7000.0f) % 1.0f;
                yield hsv(hue, 0.9f, 1.0f);
            }
            case GRADIENT -> {
                hue = (timeMs * animationSpeed / 11000.0f) % 1.0f;
                yield hsv(hue, 0.72f, 1.0f);
            }
            default -> parseColor(hexColor);
        };
    }

    public static int argb(long timeMs) {
        float alpha = opacity;
        if (pulse) alpha *= 0.72f + 0.28f * (0.5f + 0.5f * (float)Math.sin(timeMs / 260.0));
        return (Math.round(alpha * 255.0f) << 24) | (color(timeMs) & 0x00FFFFFF);
    }

    public static String colorModeLabel() {
        return switch (colorMode) {
            case HEX -> "Один цвет";
            case PALETTE -> "Палитра";
            case RAINBOW -> "Радуга";
            case GRADIENT -> "Градиент";
        };
    }

    public static int paletteSize() { return PALETTE.length; }
    public static String paletteColorName(int index) { return PALETTE_NAMES[Math.floorMod(index, PALETTE_NAMES.length)]; }
    public static int paletteColorRgb(int index) { return parseColor(PALETTE[Math.floorMod(index, PALETTE.length)]); }
    public static String paletteColorLabel() { return paletteColorName(paletteIndex); }

    public static void setPaletteIndex(int index) {
        paletteIndex = Math.floorMod(index, PALETTE.length);
        hexColor = PALETTE[paletteIndex];
        colorMode = ColorMode.PALETTE;
    }

    public static void stepPalette(int direction) { setPaletteIndex(paletteIndex + direction); }
    public static void nextPreset() { stepPalette(1); }

    private static int parseColor(String value) {
        try { return Integer.parseInt(normalizeHex(value).substring(1), 16); }
        catch (RuntimeException ignored) { return 0x55D6FF; }
    }
    private static String normalizeHex(String value) {
        if (value == null) return "#55D6FF";
        String v = value.trim().toUpperCase();
        if (!v.startsWith("#")) v = "#" + v;
        return v.matches("#[0-9A-F]{6}") ? v : "#55D6FF";
    }
    private static int hsv(float h, float s, float v) {
        float c = v * s, x = c * (1.0f - Math.abs((h * 6.0f) % 2.0f - 1.0f)), m = v - c;
        float r = 0, g = 0, b = 0;
        switch (((int)(h * 6.0f)) % 6) {
            case 0 -> { r = c; g = x; }
            case 1 -> { r = x; g = c; }
            case 2 -> { g = c; b = x; }
            case 3 -> { g = x; b = c; }
            case 4 -> { r = x; b = c; }
            default -> { r = c; b = x; }
        }
        return (Math.round((r + m) * 255) << 16) | (Math.round((g + m) * 255) << 8) | Math.round((b + m) * 255);
    }
    private static int parseInt(String v, int d) { try { return Integer.parseInt(v); } catch (RuntimeException e) { return d; } }
    private static float parseFloat(String v, float d) { try { return Float.parseFloat(v); } catch (RuntimeException e) { return d; } }
    private static int clamp(int v, int min, int max) { return Math.max(min, Math.min(max, v)); }
    private static float clamp(float v, float min, float max) { return Math.max(min, Math.min(max, v)); }
}
