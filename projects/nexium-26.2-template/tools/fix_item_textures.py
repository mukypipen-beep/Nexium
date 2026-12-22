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

# Strip chroma-key specks anywhere in the reference, including isolated ones.
for y in range(h):
    for x in range(w):
        r, g, b, a = px[x, y]
        if is_key_color(r, g, b):
            px[x, y] = (0, 0, 0, 0)

def is_background(x, y):
    r, g, b, a = px[x, y]
    return a == 0 or max(r, g, b) <= 5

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
fit_icon(bottle).save(bottle_path)
