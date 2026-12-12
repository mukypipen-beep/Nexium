# Contourium

Client-side Fabric mod for Minecraft 26.4. It replaces the vanilla block-target outline with a custom outline based on the target block's actual `VoxelShape`.

## Features

- Uses the real `VoxelShape`, not a full block-position cube. Stairs, slabs, fences, trapdoors and other non-cubic shapes retain their actual geometry.
- Enumerates the shape's edges and renders them as lines.
- Press **M** to open settings.
- Normal visibility and x-ray visibility (on-top gizmo rendering).
- Width 1–20, opacity and pulse.
- HEX/palette/rainbow/animated hue-gradient color modes.
- Settings persist in `.minecraft/config/contourium.properties`.

## Build

Requires Java 25 and Gradle 9.8.0:

```bash
gradle build
```

The JAR is written to `build/libs/contourium-1.0.1.jar`.

## Validation status

Fabric 26.4's `BEFORE_BLOCK_OUTLINE` event and `VoxelShape` APIs were checked against the 0.169.x API docs. The code has not yet passed a Gradle build or an in-game test. The x-ray path uses the on-top gizmo rendering flag; it still requires in-game verification. The current gradient mode animates hue over time rather than assigning a spatial colour gradient to each edge.
