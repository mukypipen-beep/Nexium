from collections import deque
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/nexium_template/textures/item"

def fit_icon(image, size=64):
    image.thumbnail((size - 4, size - 4), Image.Resampling.NEAREST)
    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    canvas.alpha_composite(image, ((size - image.width) // 2, (size - image.height) // 2))
    return canvas

# Quill: remove the white canvas, keep the original pen pixels and proportions.
quill_path = ROOT / "quill.png"
quill = Image.open(quill_path).convert("RGBA")
pixels = quill.load()
for y in range(quill.height):
    for x in range(quill.width):
        r, g, b, a = pixels[x, y]
        if r >= 238 and g >= 238 and b >= 238 and max(r, g, b) - min(r, g, b) <= 12:
            pixels[x, y] = (0, 0, 0, 0)
bbox = quill.getbbox()
if bbox is None:
    raise RuntimeError("Quill became empty while removing its white background")
quill = quill.crop(bbox)
fit_icon(quill).save(quill_path)

# Use the dedicated bottle artwork from references/textures, not the old UV atlas.
bottle_path = ROOT / "blue_ink_bottle.png"
reference_path = Path(__file__).resolve().parents[3] / "references/textures/Баночка.png"
bottle = Image.open(reference_path).convert("RGBA")
w, h = bottle.size
px = bottle.load()
seen = bytearray(w * h)
queue = deque()

def is_key_color(r, g, b):
    # Remove the bright red, green, blue and magenta matte pixels around the
    # supplied reference artwork without touching the dark purple glass.
    return (
        (r >= 170 and b >= 100 and g <= 90 and r - g >= 80)
        or (r >= 170 and g <= 80 and b <= 110)
        or (g >= 150 and r <= 120 and b <= 170)
        or (b >= 170 and r <= 100 and g <= 150)
    )

# Flood-fill the matte from the outside. This preserves genuine bottle pixels
# even when their colors resemble the bright chroma-key fringe.
def is_background(x, y):
    r, g, b, a = px[x, y]
    return a == 0 or max(r, g, b) <= 5 or is_key_color(r, g, b)

def add(x, y):
    i = y * w + x
    if not seen[i] and is_background(x, y):
        seen[i] = 1
        queue.append((x, y))

# Remove the black matte only where it is connected to the image boundary.
for x in range(w):
    add(x, 0); add(x, h - 1)
for y in range(h):
    add(0, y); add(w - 1, y)
while queue:
    x, y = queue.popleft()
    px[x, y] = (0, 0, 0, 0)
    if x: add(x - 1, y)
    if x + 1 < w: add(x + 1, y)
    if y: add(x, y - 1)
    if y + 1 < h: add(x, y + 1)

bbox = bottle.getbbox()
if bbox is None:
    raise RuntimeError("Reference ink bottle extraction produced an empty image")
bottle = bottle.crop(bbox)

# Keep the main connected silhouette only, then center its visible bounds on
# the square item canvas. This prevents stray transparent-edge pixels from
# shifting the icon in the hotbar and inventory.
alpha = bottle.getchannel("A")
mask = alpha.load()
mw, mh = bottle.size
visited = bytearray(mw * mh)
components = []
for yy in range(mh):
    for xx in range(mw):
        idx = yy * mw + xx
        if visited[idx] or mask[xx, yy] == 0:
            continue
        stack = [(xx, yy)]
        visited[idx] = 1
        points = []
        min_x = max_x = xx
        min_y = max_y = yy
        while stack:
            cx, cy = stack.pop()
            points.append((cx, cy))
            min_x = min(min_x, cx); max_x = max(max_x, cx)
            min_y = min(min_y, cy); max_y = max(max_y, cy)
            for nx, ny in ((cx-1,cy),(cx+1,cy),(cx,cy-1),(cx,cy+1)):
                if 0 <= nx < mw and 0 <= ny < mh:
                    ni = ny * mw + nx
                    if not visited[ni] and mask[nx, ny] > 0:
                        visited[ni] = 1
                        stack.append((nx, ny))
        components.append((len(points), (min_x, min_y, max_x + 1, max_y + 1), points))

if not components:
    raise RuntimeError("No visible bottle pixels remained after background removal")
components.sort(key=lambda item: item[0], reverse=True)
largest = components[0]
# Retain the dominant bottle shape; tiny isolated matte specks are discarded.
clean = Image.new("RGBA", bottle.size, (0, 0, 0, 0))
clean_pixels = clean.load()
source_pixels = bottle.load()
for _, _, points in components:
    if len(points) >= max(8, largest[0] // 1000):
        for xx, yy in points:
            clean_pixels[xx, yy] = source_pixels[xx, yy]

bbox = clean.getbbox()
if bbox is None:
    raise RuntimeError("Bottle silhouette cleanup produced an empty image")
bottle = clean.crop(bbox)
fit_icon(bottle, size=64).save(bottle_path)


# Replace the notebook inventory icon and the notebook's GUI paper with the
# supplied reference images. Remove only the connected dark/chroma matte so
# edge pixels belonging to the artwork remain intact.
def clean_reference(source_path):
    image = Image.open(source_path).convert("RGBA")
    w, h = image.size
    px = image.load()
    seen = bytearray(w * h)
    queue = deque()

    def key_color(r, g, b):
        return (
            max(r, g, b) <= 5
            or (r >= 170 and b >= 100 and g <= 90 and r - g >= 80)
            or (r >= 170 and g <= 80 and b <= 110)
            or (g >= 150 and r <= 120 and b <= 170)
            or (b >= 170 and r <= 100 and g <= 150)
            or (r >= 170 and g >= 140 and b <= 100)
        )

    def add(x, y):
        i = y * w + x
        r, g, b, a = px[x, y]
        if not seen[i] and (a == 0 or key_color(r, g, b)):
            seen[i] = 1
            queue.append((x, y))

    for x in range(w):
        add(x, 0); add(x, h - 1)
    for y in range(h):
        add(0, y); add(w - 1, y)
    while queue:
        x, y = queue.popleft()
        px[x, y] = (0, 0, 0, 0)
        if x: add(x - 1, y)
        if x + 1 < w: add(x + 1, y)
        if y: add(x, y - 1)
        if y + 1 < h: add(x, y + 1)

    bbox = image.getbbox()
    if bbox is None:
        raise RuntimeError(f"Reference texture is empty after cleanup: {source_path}")
    return image.crop(bbox)

def centered_texture(image, size, margin):
    image.thumbnail((size - margin * 2, size - margin * 2), Image.Resampling.LANCZOS)
    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    canvas.alpha_composite(image, ((size - image.width) // 2, (size - image.height) // 2))
    return canvas

references = Path(__file__).resolve().parents[3] / "references/textures"
notebook_reference = clean_reference(references / "блокнот.png")
centered_texture(notebook_reference, 64, 2).save(ROOT / "round_notebook.png")

page_reference = clean_reference(references / "листок.png")
gui_dir = ROOT.parent / "gui"
gui_dir.mkdir(parents=True, exist_ok=True)
centered_texture(page_reference, 512, 8).save(gui_dir / "notebook_page.png")
