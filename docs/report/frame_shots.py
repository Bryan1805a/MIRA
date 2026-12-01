"""Adds a subtle frame + padding around the phone screenshots for the report."""
import os
from PIL import Image, ImageDraw

HERE = os.path.dirname(__file__)
IMG = os.path.join(HERE, "img")

SHOTS = [
    "00-login.png",
    "01-home.png",
    "02-chat-answer.png",
    "04-drawer.png",
    "05-memory.png",
    "06-settings.png",
    "07-about.png",
    "08-code-block.png",
]

PAD = 18
BORDER = 3
BG = (255, 255, 255)
EDGE = (205, 206, 214)


def frame(name):
    source = Image.open(os.path.join(IMG, name)).convert("RGB")
    width, height = source.size

    canvas = Image.new(
        "RGB",
        (width + 2 * (PAD + BORDER), height + 2 * (PAD + BORDER)),
        BG,
    )
    canvas.paste(source, (PAD + BORDER, PAD + BORDER))

    draw = ImageDraw.Draw(canvas)
    draw.rounded_rectangle(
        [PAD, PAD, canvas.width - PAD - 1, canvas.height - PAD - 1],
        radius=26,
        outline=EDGE,
        width=BORDER,
    )

    canvas.save(os.path.join(IMG, "s-" + name))


for shot in SHOTS:
    frame(shot)

print("framed", len(SHOTS), "screenshots")
