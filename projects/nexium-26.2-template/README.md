# Template — Minecraft 26.2 Fabric prototype

This is an isolated single-player Fabric mod prototype. It does not modify the existing Nexium moderator mod at the repository root.

## Environment
- Minecraft: 26.2
- Fabric Loader: 0.19.3
- Fabric API: 0.161.0+26.2
- Fabric Loom: 1.17-SNAPSHOT
- Java: 25
- Mod version: 1.0.10
- In-game mod name: Template

## Implemented
- Registered custom quill, round notebook, blue ink bottle, and round paper items.
- Pixel-art item textures and a separate Atelier creative tab.
- Quill right-click opens the notebook only when the notebook is in the offhand. Without the notebook, the quill consumes the interaction and does nothing.
- Round notebook screen with freehand dark-blue strokes, local eraser, clear-page button, page navigation, and Ctrl+Z / Ctrl+Y history while the screen remains open.
- Right-mouse vertical gesture: upward for next page, downward for previous page; a short fold animation plays during page changes.
- Add a page from the notebook screen using one round paper sheet from the hotbar; the new page is appended without changing existing drawings. Maximum: 20 pages.
- Notebook drawings, current page, page count, and ink amounts use persistent item data components and are synced to the integrated single-player server after drawing, erasing, page changes, undo, redo, and closing the notebook.
- Ink is taken from the first non-empty ink bottle in hotbar order, left to right. The bottle shows a remaining-ink bar and tooltip.
- Crafting recipes for the blue ink bottle, notebook, and a shaped quill recipe (rabbit hide top-left, feather center, iron nugget bottom-right).
- Round paper is crafted from one vanilla paper and one pair of shears in any two crafting-grid slots. The shears are returned unchanged and are not consumed.

## Known limitations before in-game verification
- Undo history is session-only; drawings themselves persist on the notebook item.
- Ink is now charged in fixed distance units, including a minimum charge for a single-point stroke; the final feel still needs gameplay tuning.
- Notebook state and ink updates are sent to the integrated server when actions are committed. The current CI build verifies compilation and JAR packaging, not actual Minecraft gameplay. Test the mod in a clean Minecraft 26.2 Fabric instance before treating it as fully verified.

## Build
Requires JDK 25 and Gradle 9.5.1. From this directory, run:

```powershell
gradle build
```

The output JAR is written to `build/libs/template-1.0.10.jar`.
