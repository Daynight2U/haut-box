"""Generate HAUT BOX Liquid-Glass brand icons, Android adaptive launcher assets, and preview sheet
from docs/assets/icon_master.jpg.

Outputs:
  - docs/assets/icon.png (1024x1024 transparent-corner Apple superellipse squircle PNG)
  - docs/assets/icon_sheet.png (preview sheet: squircle & circle on light and dark desktops)
  - app/src/main/res/drawable-nodpi/ic_launcher_fg_art.webp (324x324 108dp adaptive icon layer)
  - app/src/main/res/drawable-nodpi/img_haut_logo.webp (256x256 squircle WebP for LoginScreen)
  - app/src/main/res/mipmap-xxhdpi/ic_launcher.webp (144x144 legacy squircle fallback)
  - app/src/main/res/mipmap-xxhdpi/ic_launcher_round.webp (144x144 legacy round fallback)
"""
from __future__ import annotations

from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
DOCS_ASSETS = ROOT / "docs" / "assets"
RES = ROOT / "app" / "src" / "main" / "res"


def superellipse_mask(size: int, exp: float = 4.2, inset: float = 0.0) -> Image.Image:
    """Anti-aliased supersampled Apple iOS superellipse squircle alpha mask."""
    ss = 2 if size >= 512 else 4
    n = size * ss
    mask = Image.new("L", (n, n), 0)
    px = mask.load()
    half = (n - 1) / 2.0
    rad = half * (1.0 - inset)
    for y in range(n):
        ny = abs((y - half) / rad)
        if ny > 1.0:
            continue
        ny_p = ny ** exp
        for x in range(n):
            nx = abs((x - half) / rad)
            if nx <= 1.0 and (nx ** exp + ny_p) <= 1.0:
                px[x, y] = 255
    return mask.resize((size, size), Image.Resampling.LANCZOS)


def circle_mask(size: int) -> Image.Image:
    ss = 4
    n = size * ss
    mask = Image.new("L", (n, n), 0)
    ImageDraw.Draw(mask).ellipse((0, 0, n - 1, n - 1), fill=255)
    return mask.resize((size, size), Image.Resampling.LANCZOS)


def make_ice_glass_bleed_canvas(size: int) -> Image.Image:
    """Matches the Liquid-Glass HAUT Box icon's airy ice-blue gradient (#E5F1FE -> #C5E0FD -> #8BC3FF)."""
    tl = (232, 243, 254)
    tr = (212, 234, 254)
    bl = (196, 223, 251)
    br = (132, 191, 254)
    im = Image.new("RGBA", (size, size))
    px = im.load()
    denom = max(1, size - 1)
    for y in range(size):
        ty = y / denom
        for x in range(size):
            tx = x / denom
            c = tuple(
                int(
                    round(
                        tl[i] * (1 - tx) * (1 - ty)
                        + tr[i] * tx * (1 - ty)
                        + bl[i] * (1 - tx) * ty
                        + br[i] * tx * ty
                    )
                )
                for i in range(3)
            )
            px[x, y] = (c[0], c[1], c[2], 255)
    return im


def extract_clean_squircle(master: Image.Image) -> tuple[Image.Image, Image.Image]:
    """Extract exact glass squircle body (excluding external drop shadow) from 634x846 master."""
    w, h = master.size
    # Verified glass squircle rim bounds on 634x846 master: x=[50..584], y=[132..694]
    x0 = int(round(w * (50.0 / 634.0)))
    y0 = int(round(h * (132.0 / 846.0)))
    x1 = int(round(w * (584.0 / 634.0)))
    y1 = int(round(h * (694.0 / 846.0)))
    crop = master.crop((x0, y0, x1, y1)).convert("RGBA")
    sz = 1024
    crop_1024 = crop.resize((sz, sz), Image.Resampling.LANCZOS)

    # 1) Transparent-outside Apple superellipse squircle (exp=3.95 matches the rounded glass corners)
    sq_mask = superellipse_mask(sz, exp=3.95, inset=0.008)
    squircle_rgba = Image.new("RGBA", (sz, sz), (0, 0, 0, 0))
    squircle_rgba.paste(crop_1024, (0, 0), sq_mask)

    # 2) Seamless full-bleed square (ice-blue gradient fills outside the glass corners smoothly)
    inner_mask = superellipse_mask(sz, exp=3.95, inset=0.045).filter(ImageFilter.GaussianBlur(radius=14))
    full_bleed = make_ice_glass_bleed_canvas(sz)
    full_bleed.paste(crop_1024, (0, 0), inner_mask)
    return squircle_rgba, full_bleed


def main() -> None:
    DOCS_ASSETS.mkdir(parents=True, exist_ok=True)
    (RES / "mipmap-xxhdpi").mkdir(parents=True, exist_ok=True)
    (RES / "drawable-nodpi").mkdir(parents=True, exist_ok=True)

    master = Image.open(DOCS_ASSETS / "icon_master.jpg")
    squircle_1024, full_bleed_1024 = extract_clean_squircle(master)

    # 1. README / Showcase 1024x1024 PNG
    squircle_1024.save(DOCS_ASSETS / "icon.png", "PNG", optimize=True)
    print("Saved:", DOCS_ASSETS / "icon.png")

    # 2. In-app LoginScreen crisp squircle WebP (256x256)
    logo_256 = squircle_1024.resize((256, 256), Image.Resampling.LANCZOS)
    logo_256.save(RES / "drawable-nodpi" / "img_haut_logo.webp", "WEBP", quality=92, method=6)
    print("Saved:", RES / "drawable-nodpi" / "img_haut_logo.webp")

    # 3. Android Adaptive Icon 108dp full-bleed canvas (324x324 = xxhdpi 108dp)
    # Frame the inner content inside ~67dp safe zone so HAUT emblem, "HAUT Box", and frosted card fit every mask
    adapt_sz = 324
    adapt_canvas = make_ice_glass_bleed_canvas(adapt_sz)
    art_sz = 204
    art_resized = full_bleed_1024.resize((art_sz, art_sz), Image.Resampling.LANCZOS)
    art_mask = superellipse_mask(art_sz, exp=3.9, inset=0.05).filter(ImageFilter.GaussianBlur(radius=6))
    offset = (adapt_sz - art_sz) // 2
    adapt_canvas.paste(art_resized, (offset, offset), art_mask)
    adapt_canvas.save(RES / "drawable-nodpi" / "ic_launcher_fg_art.webp", "WEBP", quality=92, method=6)
    print("Saved:", RES / "drawable-nodpi" / "ic_launcher_fg_art.webp")

    # 4. Legacy mipmap-xxhdpi WebPs (144x144)
    sq_144 = squircle_1024.resize((144, 144), Image.Resampling.LANCZOS)
    sq_144.save(RES / "mipmap-xxhdpi" / "ic_launcher.webp", "WEBP", quality=92, method=6)

    crop_margin = int(round(adapt_sz * (18.0 / 108.0)))
    center_72 = adapt_canvas.crop((crop_margin, crop_margin, adapt_sz - crop_margin, adapt_sz - crop_margin))
    center_144 = center_72.resize((144, 144), Image.Resampling.LANCZOS)
    rnd_144 = Image.new("RGBA", (144, 144), (0, 0, 0, 0))
    rnd_144.paste(center_144, (0, 0), circle_mask(144))
    rnd_144.save(RES / "mipmap-xxhdpi" / "ic_launcher_round.webp", "WEBP", quality=92, method=6)

    # 5. Visual QA Sheet (Light desktop + Dark desktop: Apple Squircle & Android Circle)
    sheet = Image.new("RGBA", (1280, 420), (238, 243, 251, 255))
    ImageDraw.Draw(sheet).rectangle((640, 0, 1280, 420), fill=(11, 17, 32, 255))
    sq_256 = squircle_1024.resize((256, 256), Image.Resampling.LANCZOS)
    cir_src = center_72.resize((256, 256), Image.Resampling.LANCZOS)
    cir_256 = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    cir_256.paste(cir_src, (0, 0), circle_mask(256))

    sheet.alpha_composite(sq_256, (60, 82))
    sheet.alpha_composite(cir_256, (356, 82))
    sheet.alpha_composite(sq_256, (680, 82))
    sheet.alpha_composite(cir_256, (976, 82))
    sheet.save(DOCS_ASSETS / "icon_sheet.png", "PNG", optimize=True)
    print("Saved:", DOCS_ASSETS / "icon_sheet.png")


if __name__ == "__main__":
    main()
