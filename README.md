# Contourium

Client-side Fabric mod for Minecraft 26.4. It replaces the vanilla block-target outline with a custom outline based on the targeted block's actual `VoxelShape`.

## Features in this development build

- Uses the real target `VoxelShape`, rather than a full block-position cube. Stairs, slabs, fences, trapdoors and other non-cubic shapes therefore retain their actual geometry.
- Submits the shape outline through Fabric's `BEFORE_BLOCK_OUTLINE` event and cancels the vanilla outline.
- All edges of the supplied shape are outlined.
- Press **M** to open the settings screen.
- Width: 1–20; adjustable opacity; pulse effect.
- Color modes: HEX, palette, animated rainbow and animated hue-gradient.
- Settings persist in `.minecraft/config/contourium.properties`.

## Build

Requires Java 25 and Gradle 9.8.0:

```bash
gradle build
```

The JAR is written to `build/libs/contourium-1.0.1.jar`.

## Validation notes

The Fabric 26.4 render-event and shape-outline signatures were checked against the 0.169.x API documentation and an existing 26.x implementation. This repository revision has not yet passed a Gradle build or in-game test.

The see-through switch currently selects Minecraft's translucent no-depth-write line render type. No-depth-write does not, by itself, guarantee that depth testing is disabled; true x-ray visibility remains unverified and must not be considered complete until tested in-game. The current gradient mode animates hue over time rather than assigning a different colour to each individual edge.
