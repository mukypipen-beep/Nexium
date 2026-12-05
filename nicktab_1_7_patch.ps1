$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot

$propertiesPath = Join-Path $root 'gradle.properties'
$commandMixinPath = Join-Path $root 'src\main\java\com\example\nicktab\mixin\CommandSuggestionsMixin.java'
$chatMixinPath = Join-Path $root 'src\main\java\com\example\nicktab\mixin\ChatScreenMixin.java'
$historyPath = Join-Path $root 'src\main\java\com\example\nicktab\NickHistory.java'
$configPath = Join-Path $root 'src\main\resources\nicktab.mixins.json'

$required = @($propertiesPath, $commandMixinPath, $configPath)
foreach ($path in $required) {
    if (-not (Test-Path -LiteralPath $path)) {
        throw "Required project file is missing: $path"
    }
}

$properties = [IO.File]::ReadAllText($propertiesPath)
$versionMatch = [regex]::Match($properties, '(?m)^mod_version=(\d+)\.(\d+)\s*$')
if (-not $versionMatch.Success) {
    throw 'Could not read mod_version from gradle.properties.'
}

$major = [int]$versionMatch.Groups[1].Value
$minor = [int]$versionMatch.Groups[2].Value
$newVersion = '{0}.{1}' -f $major, ($minor + 1)

$commandMixin = @'
package com.example.nicktab.mixin;

import com.example.nicktab.NickHistory;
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
            "tp", "tpa", "tpahere", "tphere", "teleport", "tpo",
            "ban", "tempban", "unban", "ipban", "banip",
            "mute", "tempmute", "unmute",
            "kick", "warn", "tempwarn", "unwarn",
            "jail", "unjail", "freeze", "unfreeze",
            "history", "checkban", "checkmute", "check", "invsee", "ec", "dupeip"
    );

    private static final Set<String> TIME_COMMANDS = Set.of(
            "tempban", "tempmute", "tempwarn"
    );

    private static final List<String> TIME_VALUES = List.of(
            "10s", "30s", "1m", "5m", "10m", "15m", "30m",
            "1h", "2h", "6h", "12h", "1d", "3d", "7d", "14d", "30d"
    );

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
        String full = parse.getReader().getString();
        String text = cursor >= 0 && cursor <= full.length() ? full.substring(0, cursor) : full;

        int commandStart = text.startsWith("/") ? 1 : 0;
        int firstSpace = text.indexOf(' ', commandStart);
        if (firstSpace < 0) {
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
            List<String> recent = NickHistory.getRecentNames();
            Map<String, Integer> recentRanks = new HashMap<>();
            for (int i = 0; i < recent.size(); i++) {
                recentRanks.put(recent.get(i).toLowerCase(Locale.ROOT), i);
            }

            names.removeIf(name -> !name.toLowerCase(Locale.ROOT).contains(query));
            names.sort(Comparator
                    .comparingInt((String name) -> name.toLowerCase(Locale.ROOT).startsWith(query) ? 0 : 1)
                    .thenComparingInt(name -> recentRanks.getOrDefault(name.toLowerCase(Locale.ROOT), Integer.MAX_VALUE))
                    .thenComparing(String.CASE_INSENSITIVE_ORDER));

            return CompletableFuture.completedFuture(buildSuggestions(text, suggestionStart, names));
        }

        if (!TIME_COMMANDS.contains(label)) {
            return original.call(dispatcher, parse, cursor);
        }

        String afterPlayer = arguments.substring(secondSpace + 1);
        if (afterPlayer.indexOf(' ') >= 0) {
            return original.call(dispatcher, parse, cursor);
        }

        int durationStart = firstSpace + 1 + secondSpace + 1;
        String query = afterPlayer.toLowerCase(Locale.ROOT);
        List<String> durations = TIME_VALUES.stream()
                .filter(value -> value.toLowerCase(Locale.ROOT).contains(query))
                .toList();

        return CompletableFuture.completedFuture(buildSuggestions(text, durationStart, durations));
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
'@

$historyClass = @'
package com.example.nicktab;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class NickHistory {
    private static final int MAX_ENTRIES = 20;
    private static final Set<String> NICK_COMMANDS = Set.of(
            "tp", "tpa", "tpahere", "tphere", "teleport", "tpo",
            "ban", "tempban", "unban", "ipban", "banip",
            "mute", "tempmute", "unmute",
            "kick", "warn", "tempwarn", "unwarn",
            "jail", "unjail", "freeze", "unfreeze",
            "history", "checkban", "checkmute", "check", "invsee", "ec", "dupeip"
    );

    private static final Path HISTORY_FILE = FabricLoader.getInstance()
            .getConfigDir().resolve("nicktab-history.txt");
    private static final Map<String, String> RECENT_NAMES = new LinkedHashMap<>();

    static {
        load();
    }

    private NickHistory() {
    }

    public static synchronized List<String> getRecentNames() {
        List<String> recent = new ArrayList<>(RECENT_NAMES.values());
        Collections.reverse(recent);
        return recent;
    }

    public static synchronized void recordFromCommand(String message) {
        if (message == null) {
            return;
        }

        String trimmed = message.trim();
        if (!trimmed.startsWith("/")) {
            return;
        }

        String[] parts = trimmed.substring(1).split("\\s+", 3);
        if (parts.length < 2) {
            return;
        }

        String command = parts[0].toLowerCase(Locale.ROOT);
        int colon = command.lastIndexOf(':');
        if (colon >= 0) {
            command = command.substring(colon + 1);
        }
        if (!NICK_COMMANDS.contains(command)) {
            return;
        }

        String nickname = parts[1].trim();
        if (nickname.isEmpty() || nickname.startsWith("@") || nickname.startsWith("~")) {
            return;
        }

        String key = nickname.toLowerCase(Locale.ROOT);
        RECENT_NAMES.remove(key);
        RECENT_NAMES.put(key, nickname);
        while (RECENT_NAMES.size() > MAX_ENTRIES) {
            String oldest = RECENT_NAMES.keySet().iterator().next();
            RECENT_NAMES.remove(oldest);
        }
        save();
    }

    private static synchronized void load() {
        if (!Files.exists(HISTORY_FILE)) {
            return;
        }
        try {
            List<String> lines = Files.readAllLines(HISTORY_FILE, StandardCharsets.UTF_8);
            for (String line : lines) {
                String nickname = line.trim();
                if (!nickname.isEmpty()) {
                    String key = nickname.toLowerCase(Locale.ROOT);
                    RECENT_NAMES.remove(key);
                    RECENT_NAMES.put(key, nickname);
                }
            }
            while (RECENT_NAMES.size() > MAX_ENTRIES) {
                String oldest = RECENT_NAMES.keySet().iterator().next();
                RECENT_NAMES.remove(oldest);
            }
        } catch (IOException error) {
            System.err.println("[NickTab] Could not load nickname history: " + error.getMessage());
        }
    }

    private static synchronized void save() {
        try {
            Files.createDirectories(HISTORY_FILE.getParent());
            Files.write(HISTORY_FILE, RECENT_NAMES.values(), StandardCharsets.UTF_8);
        } catch (IOException error) {
            System.err.println("[NickTab] Could not save nickname history: " + error.getMessage());
        }
    }
}
'@

$chatMixin = @'
package com.example.nicktab.mixin;

import com.example.nicktab.NickHistory;
import net.minecraft.client.gui.screens.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin {
    @Inject(method = "handleChatInput", at = @At("HEAD"))
    private void nicktab$recordUsedNickname(String message, boolean addToRecent, CallbackInfo ci) {
        NickHistory.recordFromCommand(message);
    }
}
'@

$config = [IO.File]::ReadAllText($configPath)
if ($config -notmatch '"ChatScreenMixin"') {
    if ($config -notmatch '"GuiManagerMixin"') {
        throw 'GuiManagerMixin entry was not found in nicktab.mixins.json.'
    }
    $config = $config.Replace('"GuiManagerMixin"', '"GuiManagerMixin",' + [Environment]::NewLine + '    "ChatScreenMixin"')
}

$backupFiles = @($commandMixinPath, $configPath)
foreach ($path in $backupFiles) {
    Copy-Item -LiteralPath $path -Destination ($path + '.1.6.bak') -Force
}
if (Test-Path -LiteralPath $historyPath) {
    Copy-Item -LiteralPath $historyPath -Destination ($historyPath + '.1.6.bak') -Force
}
if (Test-Path -LiteralPath $chatMixinPath) {
    Copy-Item -LiteralPath $chatMixinPath -Destination ($chatMixinPath + '.1.6.bak') -Force
}

$utf8NoBom = [System.Text.UTF8Encoding]::new($false)
[IO.File]::WriteAllText($commandMixinPath, $commandMixin, $utf8NoBom)
[IO.File]::WriteAllText($historyPath, $historyClass, $utf8NoBom)
[IO.File]::WriteAllText($chatMixinPath, $chatMixin, $utf8NoBom)
[IO.File]::WriteAllText($configPath, $config, $utf8NoBom)

$properties = [regex]::Replace($properties, '(?m)^mod_version=.*$', "mod_version=$newVersion")
[IO.File]::WriteAllText($propertiesPath, $properties, $utf8NoBom)

Write-Host 'NickTab patch applied.'
Write-Host "Version updated to $newVersion."
Write-Host 'Added: substring nickname search, persistent recent nickname history, cached player list, and duration suggestions.'
Write-Host 'Duration suggestions are enabled for the second argument of /tempban, /tempmute, and /tempwarn.'
Write-Host 'Existing GUI and keyboard-layout files were not changed.'
Write-Host 'Backups were saved next to the modified files with the .1.6.bak suffix.'
