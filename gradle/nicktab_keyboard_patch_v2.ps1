$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$javaRoot = Join-Path $projectRoot 'src\main\java\com\example\nicktab'
$mixinRoot = Join-Path $javaRoot 'mixin'
$utilityPath = Join-Path $javaRoot 'KeyboardLayoutSwitcher.java'
$mixinPath = Join-Path $mixinRoot 'GuiManagerMixin.java'
$configPath = Join-Path $projectRoot 'src\main\resources\nicktab.mixins.json'
$propertiesPath = Join-Path $projectRoot 'gradle.properties'
$utf8 = New-Object System.Text.UTF8Encoding($false)

foreach ($requiredPath in @($configPath, $propertiesPath, $mixinRoot)) {
    if (-not (Test-Path -LiteralPath $requiredPath)) {
        throw "Required project path not found: $requiredPath"
    }
}

$config = [System.IO.File]::ReadAllText($configPath)
$properties = [System.IO.File]::ReadAllText($propertiesPath)
$versionMatch = [regex]::Match($properties, '(?m)^mod_version=(\d+)\.(\d+)\s*$')
if (-not $versionMatch.Success) {
    throw 'Could not read a major.minor mod_version from gradle.properties.'
}

if ($config.Contains('"GuiManagerMixin"') -and (Test-Path -LiteralPath $utilityPath) -and (Test-Path -LiteralPath $mixinPath)) {
    Write-Host 'Keyboard layout patch is already installed. No files were changed.'
    exit 0
}

if (-not $config.Contains('"CommandSuggestionsMixin"')) {
    throw 'CommandSuggestionsMixin was not found in nicktab.mixins.json. No files were changed.'
}

$utilitySource = @'
package com.example.nicktab;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.util.Locale;

public final class KeyboardLayoutSwitcher {
    private KeyboardLayoutSwitcher() {
    }

    public static void activateEnglish() {
        if (!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows")) {
            return;
        }

        try (Arena arena = Arena.ofConfined()) {
            SymbolLookup user32 = SymbolLookup.libraryLookup("user32", arena);
            Linker linker = Linker.nativeLinker();

            MethodHandle loadKeyboardLayout = linker.downcallHandle(
                    user32.find("LoadKeyboardLayoutW")
                            .orElseThrow(() -> new IllegalStateException("LoadKeyboardLayoutW was not found")),
                    FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT)
            );

            MethodHandle activateKeyboardLayout = linker.downcallHandle(
                    user32.find("ActivateKeyboardLayout")
                            .orElseThrow(() -> new IllegalStateException("ActivateKeyboardLayout was not found")),
                    FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT)
            );

            String englishUs = "00000409";
            MemorySegment layoutId = arena.allocate((englishUs.length() + 1L) * 2L, 2L);
            for (int i = 0; i < englishUs.length(); i++) {
                layoutId.set(ValueLayout.JAVA_CHAR, i * 2L, englishUs.charAt(i));
            }
            layoutId.set(ValueLayout.JAVA_CHAR, englishUs.length() * 2L, '\0');

            MemorySegment layout = (MemorySegment) loadKeyboardLayout.invokeExact(layoutId, 0x00000002);
            if (layout.address() == 0L) {
                System.err.println("[NickTab] Windows could not load the ENG keyboard layout (US).");
                return;
            }

            MemorySegment previous = (MemorySegment) activateKeyboardLayout.invokeExact(layout, 0);
            if (previous.address() == 0L) {
                System.err.println("[NickTab] Windows could not activate the ENG keyboard layout (US).");
            }
        } catch (Throwable error) {
            System.err.println("[NickTab] Keyboard layout switch failed: " + error);
        }
    }
}
'@

$mixinSource = @'
package com.example.nicktab.mixin;

import com.example.nicktab.KeyboardLayoutSwitcher;
import net.minecraft.client.gui.GuiManager;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiManager.class)
public abstract class GuiManagerMixin {
    @Inject(method = "setScreen", at = @At("HEAD"))
    private void nicktab$activateEnglishWhenChatOpens(Screen screen, CallbackInfo ci) {
        if (screen instanceof ChatScreen) {
            KeyboardLayoutSwitcher.activateEnglish();
        }
    }
}
'@

[System.IO.Directory]::CreateDirectory($javaRoot) | Out-Null
[System.IO.Directory]::CreateDirectory($mixinRoot) | Out-Null
[System.IO.File]::WriteAllText($utilityPath, $utilitySource, $utf8)
[System.IO.File]::WriteAllText($mixinPath, $mixinSource, $utf8)

if (-not $config.Contains('"GuiManagerMixin"')) {
    $config = $config.Replace('"CommandSuggestionsMixin"', '"CommandSuggestionsMixin",' + [Environment]::NewLine + '    "GuiManagerMixin"')
    [System.IO.File]::WriteAllText($configPath, $config, $utf8)
}

$newVersion = '{0}.{1}' -f $versionMatch.Groups[1].Value, ([int]$versionMatch.Groups[2].Value + 1)
$properties = [regex]::Replace($properties, '(?m)^mod_version=.*$', "mod_version=$newVersion")
[System.IO.File]::WriteAllText($propertiesPath, $properties, $utf8)

Write-Host 'Patch installed: Windows ENG (US) layout will be activated when the Minecraft chat opens.'
Write-Host 'You can still switch layouts manually while the chat is open.'
Write-Host "NickTab version updated to $newVersion."
