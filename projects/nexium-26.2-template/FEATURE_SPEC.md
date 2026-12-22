# Atelier of Witch Hat — feature specification

This document records the first implementation scope for the separate Minecraft 26.2 Fabric project in this folder.

## Target environment
- Single-player worlds only for the first release.
- Persist notebook pages and ink amounts in item data so they survive world saves, game restarts, and moving items between slots.
- Drawing input and notebook UI are client-side; item state must be saved through the normal world save path.
- Multiplayer synchronization is explicitly out of scope for version 1.

## Core items

### Drawing quill
- A custom item with its own pixel-art texture.
- Visual direction: inspired by the tools in *Witch Hat Atelier*, while fitting Minecraft's pixel-art style.
- Crafting ingredients: 1 rabbit hide in the top-left slot, 1 vanilla feather in the center slot, and 1 iron nugget in the bottom-right slot.
- The quill must be in the main hand to draw.

### Ink bottle
- A custom glass ink bottle with dark blue, blue-tinted ink.
- Crafting: 4 glass blocks in the four corners and 1 ink sac in the center.
- The ink sac and glass blocks are consumed.
- Each bottle stores its own ink amount; initial capacity is 100 units.
- Show remaining ink in the inventory tooltip/display and in the notebook UI (top-right).
- Only bottles in the hotbar are eligible. Search left-to-right and use the first bottle that has ink; if it is empty, continue to the next bottle.
- Bottles in the main inventory are ignored.
- Refill mechanics and recipes are out of scope for the first implementation.

### Round notebook
- A custom round notebook item and a round-looking inventory icon (the Minecraft inventory slot itself remains square/transparent around the icon).
- Visual direction: a neat leather cover inspired by *Witch Hat Atelier*.
- Crafting ingredients: 2 iron nuggets, 2 leather, and 1 round paper sheet. Exact shaped placement is not specified yet.
- The notebook must be in the offhand and the drawing quill in the main hand to draw.
- The notebook stores up to 20 individual pages. A newly crafted notebook starts with 1 page.
- Existing drawings must survive closing the screen, switching pages, and adding pages.

## Round paper
- Crafting: 1 vanilla paper + shears produces 1 round paper sheet.
- Shears are a reusable crafting tool and must not be consumed. This is implemented by a custom shapeless crafting recipe that returns the same shears stack to its input slot.
- Round paper is used both to craft a notebook and to add pages to an existing notebook.
- Adding a page must preserve all existing notebook page data. The current prototype adds a page from the notebook screen by consuming one round paper from the hotbar; crafting-grid page insertion is not implemented yet.
- Maximum page count: 20.

## Notebook drawing screen
- One round parchment sheet is shown at a time, with a light beige, subtle paper-fiber texture and only mild edge darkening. Avoid heavy wrinkles, folds, and stains.
- Drawing is freehand with the mouse.
- Ink strokes are dark blue and initially use a fixed, modest line width (roughly 2–3 screen pixels); smooth interpolation should avoid gaps.
- Drawing requires all three conditions: notebook in offhand, quill in main hand, and at least one usable ink bottle in the hotbar.
- Ink is consumed while drawing. Exact units-per-distance/rate remain to be tuned during testing.
- Provide an eraser mode for local edits and a clear-page action for the current page only.
- Ctrl+Z undoes the last drawing/erasing action; Ctrl+Y redoes it. Undo history is per page.
- No zoom in the first version.
- Show remaining ink in the top-right corner.

## Page navigation
- Upward mouse gesture with right mouse button held: next page.
- Downward gesture with right mouse button held: previous page.
- Include a short page-turn animation around the notebook rings/binding.
- Page navigation must not alter saved drawings.
- The exact gesture threshold and animation timing are implementation details to tune.

### Opening the notebook
- Right-click while holding the quill in the main hand opens the notebook UI, but only if a notebook is in the offhand.
- If the offhand does not contain a notebook, right-click does nothing (no notebook UI and no quill action).
- If the main hand does not contain the quill, this right-click opening behavior does not apply.
- No separate keybind is required for opening the notebook.
- While the notebook UI is open, right-click input is handled by the notebook UI for page-turn gestures and must not trigger the quill's normal use action.

## Right-click input handling
- Do not add a separate keybind.
- A right-click while the quill is in the main hand must open the notebook screen only when the notebook is in the offhand.
- If the offhand does not contain the notebook, the interaction is consumed safely: no screen opens and no ordinary quill action runs.
- Implement this by intercepting the quill's use interaction before its normal action, then opening the client screen when the offhand check passes.
- While the notebook screen is open, right-click is reserved for the page-turn gesture and must not trigger a world interaction.

## Explicitly deferred
- Ink refill system and refill recipes.
- Additional ink colors or magical properties.
- Spell casting / magic-circle recognition.
- Zoom and other advanced drawing tools.
