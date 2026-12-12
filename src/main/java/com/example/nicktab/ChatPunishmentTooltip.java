package com.example.nicktab;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ChatPunishmentTooltip {
    private static final Pattern NICK_PATTERN = Pattern.compile("[A-Za-z0-9_]{3,16}");
    // Hover events keep this same mutable component reference, so old chat messages
    // can display updated counts without being removed and reinserted.
    private static final Map<String, MutableComponent> LIVE_TOOLTIPS = new LinkedHashMap<>();
    private static final List<MutableComponent> LIVE_NICK_COMPONENTS = new ArrayList<>();

    private ChatPunishmentTooltip() {
    }

    public static Component decorate(Component message) {
        if (message == null || !ModSettings.isChatRuleTooltipEnabled()) return message;
        boolean flappyAc = message.getString().contains("[FlappyAC]");
        Map<String, String> names = knownNames();
        if (flappyAc) {
            Matcher offender = Pattern.compile("(?i)\\[FlappyAC\\].*?Игрок\\s+([A-Za-z0-9_]{1,16})\\s+провалил проверку")
                    .matcher(message.getString());
            if (offender.find()) addName(names, offender.group(1));
        }
        return decorateNode(message, names, flappyAc);
    }

    private static Map<String, String> knownNames() {
        Map<String, String> names = new LinkedHashMap<>();
        addNames(names, NickRegistry.allKnown());
        addNames(names, PunishLog.recent());

        Minecraft client = Minecraft.getInstance();
        if (client.getConnection() != null) {
            client.getConnection().getOnlinePlayers().forEach(info ->
                    addName(names, info.getProfile().name()));
        }
        return names;
    }

    private static void addNames(Map<String, String> names, Iterable<String> values) {
        for (String value : values) addName(names, value);
    }

    private static void addName(Map<String, String> names, String nick) {
        if (nick != null && NICK_PATTERN.matcher(nick).matches()) {
            names.putIfAbsent(nick.toLowerCase(Locale.ROOT), nick);
        }
    }


    private static MutableComponent stylePlainText(String text, net.minecraft.network.chat.Style baseStyle,
                                            boolean flappyAc) {
        if (!flappyAc || text.isEmpty()) {
            return Component.literal(text).withStyle(baseStyle);
        }

        MutableComponent result = Component.empty();
        Pattern special = Pattern.compile("\\[FlappyAC\\]|×\\d+");
        Matcher matcher = special.matcher(text);
        int cursor = 0;
        while (matcher.find()) {
            if (matcher.start() > cursor) {
                result.append(Component.literal(text.substring(cursor, matcher.start()))
                        .withStyle(baseStyle));
            }
            String token = matcher.group();
            int color = token.equals("[FlappyAC]") ? 0xFFAAFF55 : 0xFF55AAFF;
            result.append(Component.literal(token).withStyle(baseStyle.withColor(color)));
            cursor = matcher.end();
        }
        if (cursor < text.length()) {
            result.append(Component.literal(text.substring(cursor)).withStyle(baseStyle));
        }
        return result;
    }

    private static Component decorateNode(Component component, Map<String, String> names, boolean flappyAc) {
        MutableComponent result;

        if (component.getContents() instanceof TranslatableContents translated) {
            Object[] args = translated.getArgs().clone();
            for (int i = 0; i < args.length; i++) {
                if (args[i] instanceof Component argument) {
                    args[i] = decorateNode(argument, names, flappyAc);
                } else if (args[i] instanceof String argumentText) {
                    args[i] = decorateNode(Component.literal(argumentText), names, flappyAc);
                }
            }
            result = Component.translatableWithFallback(
                    translated.getKey(), translated.getFallback(), args
            ).withStyle(component.getStyle());
        } else if (component.getContents() instanceof PlainTextContents plainText) {
            // Read only this node's literal text. getString() also includes siblings,
            // which are appended below and would otherwise be displayed more than once.
            result = decorateText(plainText.text(), component.getStyle(), names, flappyAc);
        } else {
            // Keep dynamic contents (score, selector, keybind, etc.) intact.
            // Their siblings are still traversed and decorated below.
            result = MutableComponent.create(component.getContents())
                    .withStyle(component.getStyle());
        }

        for (Component sibling : component.getSiblings()) {
            result.append(decorateNode(sibling, names, flappyAc));
        }
        return result;
    }

    private static MutableComponent decorateText(String text, net.minecraft.network.chat.Style baseStyle,
                                                  Map<String, String> names, boolean flappyAc) {
        List<String> orderedNames = new ArrayList<>(names.values());
        orderedNames.sort(Comparator.comparingInt(String::length).reversed());

        if (orderedNames.isEmpty()) {
            return stylePlainText(text, baseStyle, flappyAc);
        }

        String alternatives = orderedNames.stream()
                .map(Pattern::quote)
                .reduce((a, b) -> a + "|" + b)
                .orElse("");
        Pattern pattern = Pattern.compile(
                "(?i)(?<![A-Za-z0-9_])(?:" + alternatives + ")(?![A-Za-z0-9_])"
        );
        Matcher matcher = pattern.matcher(text);
        MutableComponent result = Component.empty().withStyle(baseStyle);
        int cursor = 0;
        while (matcher.find()) {
            if (matcher.start() > cursor) {
                result.append(stylePlainText(text.substring(cursor, matcher.start()), baseStyle, flappyAc));
            }
            String shownNick = matcher.group();
            String canonicalNick = names.getOrDefault(
                    shownNick.toLowerCase(Locale.ROOT), shownNick);
            MutableComponent nickComponent = Component.literal(shownNick).withStyle(
                    (flappyAc ? baseStyle.withColor(0xFFEEA45B) : baseStyle)
                            .withHoverEvent(ModSettings.isChatRuleTooltipEnabled()
                                    ? new HoverEvent.ShowText(buildTooltip(canonicalNick)) : null)
            );
            synchronized (ChatPunishmentTooltip.class) {
                LIVE_NICK_COMPONENTS.add(nickComponent);
            }
            result.append(nickComponent);
            cursor = matcher.end();
        }
        if (cursor < text.length()) {
            result.append(stylePlainText(text.substring(cursor), baseStyle, flappyAc));
        }
        return result;
    }

    private static synchronized Component buildTooltip(String nick) {
        String key = nick.toLowerCase(Locale.ROOT);
        MutableComponent tooltip = LIVE_TOOLTIPS.computeIfAbsent(key, ignored -> Component.empty());
        refreshTooltip(tooltip, nick);
        return tooltip;
    }

    /** Updates the existing tooltip components referenced by already-visible chat messages. */
    public static synchronized void refreshTooltips() {
        boolean enabled = ModSettings.isChatRuleTooltipEnabled();
        for (Map.Entry<String, MutableComponent> entry : LIVE_TOOLTIPS.entrySet()) {
            refreshTooltip(entry.getValue(), entry.getKey());
        }
        // Remove the hover event itself from nick components already inserted into chat.
        // Clearing only the tooltip text leaves an empty hover box, which is still visible.
        for (MutableComponent nickComponent : LIVE_NICK_COMPONENTS) {
            String nick = nickComponent.getString();
            HoverEvent hover = enabled
                    ? new HoverEvent.ShowText(buildTooltip(nick))
                    : null;
            nickComponent.setStyle(nickComponent.getStyle().withHoverEvent(hover));
        }
    }

    private static void refreshTooltip(MutableComponent tooltip, String nick) {
        tooltip.getSiblings().clear();
        if (!ModSettings.isChatRuleTooltipEnabled()) return;
        Map<String, Integer> counts = PunishLog.ruleCountsFor(nick);
        if (counts.isEmpty()) {
            tooltip.append(Component.literal("No history"));
            return;
        }

        boolean first = true;
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            if (!first) tooltip.append(Component.literal("\n"));
            tooltip.append(Component.literal(entry.getKey() + " — x" + entry.getValue()));
            first = false;
        }
    }
}
