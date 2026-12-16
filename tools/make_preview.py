"""Compose a clean 4-screen showcase strip (docs/assets/preview.png) from Roborazzi renders."""
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
ROBO = ROOT / "app" / "build" / "outputs" / "roborazzi"
OUT = ROOT / "docs" / "assets" / "preview.png"

SCREENS = [
    ROBO / "today_dark.png",
    ROBO / "schedule_light.png",
    ROBO / "academic_grade_dark.png",
    ROBO / "campus_light.png",
]


def rounded(img: Image.Image, radius: int) -> Image.Image:
    mask = Image.new("L", img.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, img.width - 1, img.height - 1), radius=radius, fill=255)
    out = Image.new("RGBA", img.size, (0, 0, 0, 0))
    out.paste(img, (0, 0), mask)
    return out


def main() -> None:
    w, h = 360, 778
    gap = 28
    pad_x, pad_y = 36, 36
    total_w = pad_x * 2 + w * len(SCREENS) + gap * (len(SCREENS) - 1)
    total_h = pad_y * 2 + h

    canvas = Image.new("RGBA", (total_w, total_h), (11, 18, 36, 255))
    for i, path in enumerate(SCREENS):
        im = Image.open(path).convert("RGBA").resize((w, h), Image.Resampling.LANCZOS)
        framed = rounded(im, 32)
        x = pad_x + i * (w + gap)
        # Subtle border ring
        bd = Image.new("RGBA", (w + 4, h + 4), (0, 0, 0, 0))
        ImageDraw.Draw(bd).rounded_rectangle(
            (0, 0, w + 3, h + 3), radius=34, outline=(255, 255, 255, 48), width=2
        )
        canvas.alpha_composite(framed, (x, pad_y))
        canvas.alpha_composite(bd, (x - 2, pad_y - 2))

    OUT.parent.mkdir(parents=True, exist_ok=True)
    canvas.save(OUT, optimize=True)
    print("Saved:", OUT)


if __name__ == "__main__":
    main()
