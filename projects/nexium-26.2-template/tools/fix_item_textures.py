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

# Ink bottle source is a UV atlas, not a usable flat item sprite. Isolate the
# center/front bottle (including its label) and remove only the exterior
# background connected to the crop boundary.
bottle_path = ROOT / "blue_ink_bottle.png"
atlas = Image.open(bottle_path).convert("RGBA")
if atlas.size != (1254, 1254):
    raise RuntimeError(f"Unexpected ink bottle atlas size: {atlas.size}")
bottle = atlas.crop((405, 380, 835, 875))
w, h = bottle.size
px = bottle.load()
seen = bytearray(w * h)
queue = deque()

def is_background(x, y):
    r, g, b, a = px[x, y]
    if a == 0:
        return True
    # Black atlas canvas and stray magenta/red/green keying pixels.
    if max(r, g, b) <= 5:
        return True
    if r >= 170 and b >= 100 and g <= 90 and r - g >= 80:
        return True
    if r >= 170 and g <= 80 and b <= 110:
        return True
    if g >= 150 and r <= 120 and b <= 170:
        return True
    return False

def add(x, y):
    i = y * w + x
    if not seen[i] and is_background(x, y):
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

bbox = bottle.getbbox()
if bbox is None:
    raise RuntimeError("Ink bottle extraction produced an empty image")
bottle = bottle.crop(bbox)
fit_icon(bottle).save(bottle_path)
