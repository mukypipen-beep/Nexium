# Contourium

Client-side Fabric mod for Minecraft 26.2. It replaces the vanilla block-target outline with a custom outline based on the target block's actual `VoxelShape`.

## Features

- Uses actual block collision/outline shape geometry rather than a full block-position cube.
- Press the configurable **Open Contourium settings** key to open the menu. Default: **M**.
- The key is registered with Fabric and appears in **Options → Controls → Key Binds → Miscellaneous**.
- Menu buttons and sliders immediately update the selected setting and save it to config.
- Normal/x-ray visibility, width 1–20, opacity, pulse, HEX/palette/rainbow/animated hue modes.
- Palette color selection uses a slider with named, color-tinted labels; changes apply without closing the menu.
- Settings persist in `.minecraft/config/contourium.properties`.
- Mod icon is included as a valid 128×128 PNG.

## Build

Requires Java 25 and Gradle 9.7.1. Run `gradle build`. The JAR is written to `build/libs/contourium-1.0.11.jar`.

## Validation

CI verifies compilation and checks that the icon asset is a valid PNG. In-game visual validation is still required.
