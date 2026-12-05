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