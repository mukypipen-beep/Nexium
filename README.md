# Contourium

Client-side Fabric mod for Minecraft 26.4. It replaces the vanilla block-target outline with a custom outline based on the target block's actual `VoxelShape`.

## Features

- Uses actual block collision/outline shape geometry rather than a full block-position cube.
- Press the configurable **Open Contourium settings** key to open the menu. Default: **M**.
- The key is registered with Fabric and appears in **Options → Controls → Key Binds → Miscellaneous**. Rebind it there to any available key.
- Menu buttons and sliders immediately update the selected setting and save it to config.
- Normal/x-ray visibility, width 1–20, opacity, pulse, HEX/palette/rainbow/animated hue modes.
- Palette color selection uses a slider with named, color-tinted labels; changes apply without closing the menu.
- Settings persist in `.minecraft/config/contourium.properties`.
- Mod icon metadata declares separate valid 128×128, 64×64 and 32×32 PNG assets for interfaces that select icon resolution from Fabric metadata.

## Build

Requires Java 25 and Gradle 9.8.0. Run `gradle build`. The JAR is written to `build/libs/contourium-1.0.9.jar`.

## Validation

The CI build validates compilation and verifies every declared icon asset is a valid PNG of the declared dimensions. Launcher profile icons are controlled by the launcher itself; a mod JAR cannot force every launcher to display a per-mod icon. The standalone icon artwork is also available at `src/main/resources/assets/contourium/icon.png`. In-game visual validation is still required.
