package com.example.nicktab.mixin;

import com.example.nicktab.ModSettings;
import com.example.nicktab.NickRegistry;
import com.example.nicktab.ServerRules;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

@Mixin(CommandSuggestions.class)
public abstract class CommandSuggestionsMixin {
    private static final Set<String> NICKTAB_COMMANDS = Set.of(
        "fly", "tp", "tpa", "tpahere", "tphere", "teleport", "tpo",
        "ban", "tempban", "unban", "ipban", "banip", "muteip", "ipmute", "dupeip",
        "mute", "tempmute", "unmute",
        "kick", "warn", "tempwarn", "unwarn",
        "jail", "unjail", "freeze", "unfreeze",
        "history", "checkban", "checkmute", "check", "invsee", "ec"
    );

    private static final Set<String> ADMIN_COMMANDS = Set.of(
        "ban", "mute", "banip", "ipban", "muteip", "ipmute",
        "tempban", "tempmute", "kick", "warn", "tempwarn",
        "unban", "unmute", "unwarn", "jail", "unjail",
        "freeze", "unfreeze", "dupeip", "gamemode",
        "fly", "tpo", "tp", "tpa", "tpahere", "tphere", "teleport",
        "history", "checkban", "checkmute", "check", "invsee", "ec"
    );

    private static final Set<String> TIME_COMMANDS = Set.of("tempban", "tempmute", "tempwarn");
    private static final Set<String> REASON_COMMANDS = Set.of("ban", "ipban", "banip", "mute", "kick", "warn", "jail", "freeze");

    private static ClientPacketListener cachedConnection;
    private static List<String> cachedPlayerNames = List.of();
    private static long lastPlayerCacheRefresh;
    private static final long PLAYER_CACHE_NANOS = 1_000_000_000L;

    @WrapOperation(
        method = "updateCommandInfo",
        at = @At(
            value = "INVOKE",
            target = "Lcom/mojang/brigadier/CommandDispatcher;getCompletionSuggestions(Lcom/mojang/brigadier/ParseResults;I)Ljava/util/concurrent/CompletableFuture;"
        )
    )
    private CompletableFuture<Suggestions> nicktab$addLocalSuggestions(
        CommandDispatcher<?> dispatcher,
        ParseResults<?> parse,
        int cursor,
        Operation<CompletableFuture<Suggestions>> original
    ) {
        if (!ModSettings.isEnabled()) {
            return original.call(dispatcher, parse, cursor);
        }

        String full = parse.getReader().getString();
        String text = cursor >= 0 && cursor <= full.length() ? full.substring(0, cursor) : full;
        int commandStart = text.startsWith("/") ? 1 : 0;
        int firstSpace = text.indexOf(' ', commandStart);
        if (firstSpace < 0) {
            if (text.startsWith("/")) {
                return original.call(dispatcher, parse, cursor)
                    .thenApply(CommandSuggestionsMixin::sortAdminCommandsFirst);
            }
            return original.call(dispatcher, parse, cursor);
        }

        String label = text.substring(commandStart, firstSpace).toLowerCase(Locale.ROOT);
        int colon = label.lastIndexOf(':');
        if (colon >= 0) {
            label = label.substring(colon + 1);
        }

        String arguments = text.substring(firstSpace + 1);
        int secondSpace = arguments.indexOf(' ');

        if (secondSpace < 0) {
            if (label.equals("gamemode") || label.equals("gm")) {
                String modeQuery = arguments.toLowerCase(Locale.ROOT);
                List<String> modes = List.of("survival", "spectator").stream()
                    .filter(mode -> mode.startsWith(modeQuery))
                    .toList();
                return CompletableFuture.completedFuture(buildSuggestions(text, firstSpace + 1, modes));
            }

            if (!NICKTAB_COMMANDS.contains(label)) {
                return original.call(dispatcher, parse, cursor);
            }

            ClientPacketListener connection = Minecraft.getInstance().getConnection();
            if (connection == null) {
                return original.call(dispatcher, parse, cursor);
            }

            String query = arguments.toLowerCase(Locale.ROOT);
            int suggestionStart = firstSpace + 1;
            List<String> names = new ArrayList<>(getCachedPlayerNames(connection));
            Set<String> onlineNames = new java.util.HashSet<>();
            for (String online : names) {
                onlineNames.add(online.toLowerCase(Locale.ROOT));
            }

            Set<String> haveNames = new java.util.HashSet<>(onlineNames);
            for (String known : NickRegistry.allKnown()) {
                if (haveNames.add(known.toLowerCase(Locale.ROOT))) {
                    names.add(known);
                }
            }

            List<String> recent = NickRegistry.allKnown();
            Map<String, Integer> recentRanks = new HashMap<>();
            for (int i = 0; i < recent.size(); i++) {
                recentRanks.put(recent.get(i).toLowerCase(Locale.ROOT), i);
            }

            names.removeIf(name -> !name.toLowerCase(Locale.ROOT).contains(query));
            names.sort(Comparator
                // Online players always stay above offline names, regardless of recency.
                .comparingInt((String name) -> onlineNames.contains(name.toLowerCase(Locale.ROOT)) ? 0 : 1)
                .thenComparingInt(name -> name.toLowerCase(Locale.ROOT).startsWith(query) ? 0 : 1)
                .thenComparingInt(name -> recentRanks.getOrDefault(name.toLowerCase(Locale.ROOT), Integer.MAX_VALUE))
                .thenComparing(String.CASE_INSENSITIVE_ORDER));

            return CompletableFuture.completedFuture(buildSuggestions(text, suggestionStart, names));
        }

        if (!TIME_COMMANDS.contains(label)) {
            if (REASON_COMMANDS.contains(label)) {
                String ruleQuery = arguments.substring(secondSpace + 1);
                if (ruleQuery.indexOf(' ') < 0) {
                    ServerRules.ensureLoaded();
                    return CompletableFuture.completedFuture(buildSuggestions(
                        text,
                        firstSpace + 1 + secondSpace + 1,
                        ServerRules.ruleNumbers(ruleQuery)
                    ));
                }
            }
            return original.call(dispatcher, parse, cursor);
        }

        ServerRules.ensureLoaded();
        String afterPlayer = arguments.substring(secondSpace + 1);
        int thirdSpace = afterPlayer.indexOf(' ');

        if (thirdSpace >= 0) {
            String selectedDuration = afterPlayer.substring(0, thirdSpace).trim();
            String ruleQuery = afterPlayer.substring(thirdSpace + 1);
            if (ruleQuery.indexOf(' ') < 0) {
                List<String> points = ServerRules.punishmentRuleNumbers(label, selectedDuration).stream()
                    .filter(value -> value.startsWith(ruleQuery))
                    .toList();
                int start = firstSpace + 1 + secondSpace + 1 + thirdSpace + 1;
                return CompletableFuture.completedFuture(buildSuggestions(text, start, points));
            }
            return original.call(dispatcher, parse, cursor);
        }

        int durationStart = firstSpace + 1 + secondSpace + 1;
        String query = afterPlayer.toLowerCase(Locale.ROOT);
        List<String> durations = ServerRules.punishmentDurations(label).stream()
            .filter(value -> value.toLowerCase(Locale.ROOT).startsWith(query))
            .toList();

        return CompletableFuture.completedFuture(buildSuggestions(text, durationStart, durations));
    }

    private static Suggestions sortAdminCommandsFirst(Suggestions suggestions) {
        List<Suggestion> sorted = new ArrayList<>(suggestions.getList());
        sorted.sort(Comparator
            .comparingInt((Suggestion suggestion) -> {
                String command = suggestion.getText();
                if (command.startsWith("/")) {
                    command = command.substring(1);
                }
                int space = command.indexOf(' ');
                if (space >= 0) {
                    command = command.substring(0, space);
                }
                int colon = command.lastIndexOf(':');
                if (colon >= 0) {
                    command = command.substring(colon + 1);
                }
                command = command.toLowerCase(Locale.ROOT);
                if (command.equals("fly")) return 0;
                if (command.equals("tpo")) return 1;
                return ADMIN_COMMANDS.contains(command) ? 2 : 3;
            })
            .thenComparing(suggestion -> suggestion.getText(), String.CASE_INSENSITIVE_ORDER));
        return new Suggestions(suggestions.getRange(), sorted);
    }

    private static List<String> getCachedPlayerNames(ClientPacketListener connection) {
        long now = System.nanoTime();
        if (connection != cachedConnection || now - lastPlayerCacheRefresh >= PLAYER_CACHE_NANOS) {
            List<String> names = new ArrayList<>();
            for (PlayerInfo info : connection.getOnlinePlayers()) {
                String name = info.getProfile().name();
                if (name != null && !name.isBlank()) {
                    names.add(name);
                }
            }
            names.sort(String.CASE_INSENSITIVE_ORDER);
            cachedPlayerNames = List.copyOf(names);
            cachedConnection = connection;
            lastPlayerCacheRefresh = now;
        }
        return cachedPlayerNames;
    }

    private static Suggestions buildSuggestions(String input, int start, List<String> values) {
        StringRange range = StringRange.between(start, input.length());
        List<Suggestion> suggestions = new ArrayList<>(values.size());
        for (String value : values) {
            suggestions.add(new Suggestion(range, value));
        }
        return new Suggestions(range, suggestions);
    }
}
