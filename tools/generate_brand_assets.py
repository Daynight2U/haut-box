"""Generate HAUT BOX v2.0 Luminous Prism Box brand icons and visual preview sheet.

Outputs:
  - docs/assets/icon.png (1024x1024 rounded squircle icon for README & showcase)
  - docs/assets/icon_sheet.png (preview sheet: squircle, circle, dark wallpaper, monochrome)
  - app/src/main/res/mipmap-xxhdpi/ic_launcher.webp (compact legacy fallback)
  - app/src/main/res/mipmap-xxhdpi/ic_launcher_round.webp (compact legacy round fallback)
"""
from __future__ import annotations

import math
from pathlib import Path
from PIL import Image, ImageChops, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
DOCS_ASSETS = ROOT / "docs" / "assets"
RES = ROOT / "app" / "src" / "main" / "res"


def lerp(a: float, b: float, t: float) -> float:
    return a + (b - a) * t


def lerp_color(c1: tuple[int, int, int], c2: tuple[int, int, int], t: float) -> tuple[int, int, int]:
    t = max(0.0, min(1.0, t))
    return (
        int(round(lerp(c1[0], c2[0], t))),
        int(round(lerp(c1[1], c2[1], t))),
        int(round(lerp(c1[2], c2[2], t))),
    )


def make_gradient_rect(size: int, c_tl, c_br) -> Image.Image:
    base = Image.new("RGBA", (size, size))
    px = base.load()
    denom = 2.0 * max(1, size - 1)
    for y in range(size):
        for x in range(size):
            t = (x + y) / denom
            r, g, b = lerp_color(c_tl, c_br, t)
            px[x, y] = (r, g, b, 255)
    return base


def make_radial_backdrop(size: int) -> Image.Image:
    """Deep midnight sapphire backdrop with luminous cobalt + sky aurora halo."""
    bg = Image.new("RGBA", (size, size), (7, 14, 34, 255))

    def add_glow(cx_f: float, cy_f: float, rad_f: float, rgb: tuple[int, int, int], max_a: int, pwr: float):
        nonlocal bg
        glow = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        d = ImageDraw.Draw(glow)
        cx, cy = int(size * cx_f), int(size * cy_f)
        for step in range(44, 0, -1):
            frac = step / 44.0
            rad = int(size * rad_f * frac)
            alpha = int(max_a * (1.0 - frac) ** pwr)
            d.ellipse((cx - rad, cy - rad, cx + rad, cy + rad), fill=(rgb[0], rgb[1], rgb[2], alpha))
        bg = Image.alpha_composite(bg, glow)

    add_glow(0.50, 0.45, 0.68, (37, 99, 235), 115, 1.8)
    add_glow(0.32, 0.22, 0.50, (56, 189, 248), 85, 2.0)
    add_glow(0.78, 0.80, 0.52, (99, 102, 241), 80, 1.9)
    return bg


def draw_prism_foreground(size: int, scale: float = 1.0, monochrome: bool = False) -> Image.Image:
    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    cx = size * 0.5
    cy = size * 0.50
    r = size * 0.262 * scale
    dx = r * math.cos(math.radians(30))
    dy = r * math.sin(math.radians(30))

    t_pt = (cx, cy - r)
    tr_pt = (cx + dx, cy - dy)
    br_pt = (cx + dx, cy + dy)
    b_pt = (cx, cy + r)
    bl_pt = (cx - dx, cy + dy)
    tl_pt = (cx - dx, cy - dy)
    c_pt = (cx, cy - r * 0.025)

    outer_pts = [t_pt, tr_pt, br_pt, b_pt, bl_pt, tl_pt]
    clip_mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(clip_mask).polygon(outer_pts, fill=255)

    if not monochrome:
        shadow = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        ImageDraw.Draw(shadow).polygon(outer_pts, fill=(2, 6, 20, 165))
        shadow = shadow.filter(ImageFilter.GaussianBlur(radius=size * 0.036))
        canvas = Image.alpha_composite(canvas, ImageChops.offset(shadow, 0, int(size * 0.022)))

    def fill_poly_grad(pts, c1, c2):
        mask = Image.new("L", (size, size), 0)
        ImageDraw.Draw(mask).polygon(pts, fill=255)
        grad = make_gradient_rect(size, c1, c2)
        layer = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        layer.paste(grad, (0, 0), mask)
        return layer

    # Architectural "H" coordinates anchored symmetrically on left & right faces
    u_l = 0.42
    lx = lerp(tl_pt[0], c_pt[0], u_l)
    ly_top = lerp(tl_pt[1], c_pt[1], u_l) + r * 0.25
    ly_bot = lerp(bl_pt[1], b_pt[1], u_l) - r * 0.17

    u_r = 0.58
    rx = lerp(c_pt[0], tr_pt[0], u_r)
    ry_top = lerp(c_pt[1], tr_pt[1], u_r) + r * 0.25
    ry_bot = lerp(b_pt[1], br_pt[1], u_r) - r * 0.17

    ly_mid = (ly_top + ly_bot) * 0.5
    ry_mid = (ry_top + ry_bot) * 0.5
    slope = dy / dx
    c_mid_y = ly_mid + (cx - lx) * slope

    if monochrome:
        layer = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        ImageDraw.Draw(layer).polygon(outer_pts, fill=(255, 255, 255, 255))
        cut = Image.new("L", (size, size), 255)
        cd = ImageDraw.Draw(cut)
        w_line = max(2, int(round(size * 0.018)))
        cd.line([tl_pt, c_pt, tr_pt], fill=0, width=w_line)
        cd.line([c_pt, b_pt], fill=0, width=w_line)
        h_w = max(2, int(round(size * 0.028)))
        cd.line([(lx, ly_top), (lx, ly_bot)], fill=0, width=h_w)
        cd.line([(rx, ry_top), (rx, ry_bot)], fill=0, width=h_w)
        cd.line([(lx, ly_mid), (cx, c_mid_y), (rx, ry_mid)], fill=0, width=h_w)
        layer.putalpha(ImageChops.multiply(layer.getchannel("A"), cut))
        return layer

    # Build clipped prism body
    prism = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    prism = Image.alpha_composite(prism, fill_poly_grad([tl_pt, c_pt, b_pt, bl_pt], (30, 64, 175), (15, 36, 98)))
    prism = Image.alpha_composite(prism, fill_poly_grad([c_pt, tr_pt, br_pt, b_pt], (59, 130, 246), (29, 78, 216)))
    prism = Image.alpha_composite(prism, fill_poly_grad([t_pt, tr_pt, c_pt, tl_pt], (165, 243, 252), (37, 99, 235)))

    # Crisp specular Y-spine clipped strictly inside the cube polygon
    edge = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    ed = ImageDraw.Draw(edge)
    ridge_w = max(2, int(round(size * 0.0095)))
    ed.line([tl_pt, c_pt, tr_pt], fill=(224, 242, 254, 225), width=ridge_w)
    ed.line([c_pt, b_pt], fill=(147, 197, 253, 180), width=ridge_w)
    prism = Image.alpha_composite(prism, edge)

    # Soft inner glow for H
    h_glow = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    hgd = ImageDraw.Draw(h_glow)
    bar_w = max(3, int(round(size * 0.0255)))
    hgd.line([(lx, ly_top), (lx, ly_bot)], fill=(186, 230, 253, 85), width=int(bar_w * 1.9))
    hgd.line([(rx, ry_top), (rx, ry_bot)], fill=(224, 242, 254, 95), width=int(bar_w * 1.9))
    hgd.line([(lx, ly_mid), (cx, c_mid_y), (rx, ry_mid)], fill=(224, 242, 254, 95), width=int(bar_w * 1.9))
    h_glow = h_glow.filter(ImageFilter.GaussianBlur(radius=size * 0.013))
    prism = Image.alpha_composite(prism, h_glow)

    # Crisp architectural isometric H bars (drawn as exact parallelograms/caps so joints are razor sharp)
    def draw_capsule(d: ImageDraw.ImageDraw, p1, p2, w: float, color):
        d.line([p1, p2], fill=color, width=int(round(w)))
        rad = w * 0.46
        for p in (p1, p2):
            d.ellipse((p[0] - rad, p[1] - rad, p[0] + rad, p[1] + rad), fill=color)

    # Left-face H stroke (soft ice-blue tint to respect shading)
    h_left = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    hl_d = ImageDraw.Draw(h_left)
    draw_capsule(hl_d, (lx, ly_top), (lx, ly_bot), bar_w, (219, 238, 255, 245))
    # Left half of crossbar up to cx
    dy_half = bar_w * 0.50
    hl_d.polygon(
        [
            (lx, ly_mid - dy_half),
            (cx, c_mid_y - dy_half),
            (cx, c_mid_y + dy_half),
            (lx, ly_mid + dy_half),
        ],
        fill=(219, 238, 255, 245),
    )
    prism = Image.alpha_composite(prism, h_left)

    # Right-face H stroke (pure crisp white)
    h_right = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    hr_d = ImageDraw.Draw(h_right)
    draw_capsule(hr_d, (rx, ry_top), (rx, ry_bot), bar_w, (255, 255, 255, 252))
    hr_d.polygon(
        [
            (cx, c_mid_y - dy_half),
            (rx, ry_mid - dy_half),
            (rx, ry_mid + dy_half),
            (cx, c_mid_y + dy_half),
        ],
        fill=(255, 255, 255, 252),
    )
    prism = Image.alpha_composite(prism, h_right)

    # Clip everything strictly to the clean hexagon silhouette
    clipped = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    clipped.paste(prism, (0, 0), clip_mask)
    return Image.alpha_composite(canvas, clipped)


def squircle_mask(size: int, radius_ratio: float = 0.225) -> Image.Image:
    mask = Image.new("L", (size, size), 0)
    r = int(round(size * radius_ratio))
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, size - 1, size - 1), radius=r, fill=255)
    return mask


def circle_mask(size: int) -> Image.Image:
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).ellipse((0, 0, size - 1, size - 1), fill=255)
    return mask


def main() -> None:
    DOCS_ASSETS.mkdir(parents=True, exist_ok=True)
    (RES / "mipmap-xxhdpi").mkdir(parents=True, exist_ok=True)

    master_sz = 1600
    bg = make_radial_backdrop(master_sz)
    fg = draw_prism_foreground(master_sz, scale=1.24)
    full = Image.alpha_composite(bg, fg)

    icon_1024 = full.resize((1024, 1024), Image.Resampling.LANCZOS)
    sq_out = Image.new("RGBA", (1024, 1024), (0, 0, 0, 0))
    sq_out.paste(icon_1024, (0, 0), squircle_mask(1024))
    sq_out.save(DOCS_ASSETS / "icon.png", optimize=True)
    print("Saved:", DOCS_ASSETS / "icon.png")

    legacy_sq = full.resize((144, 144), Image.Resampling.LANCZOS)
    sq_144 = Image.new("RGBA", (144, 144), (0, 0, 0, 0))
    sq_144.paste(legacy_sq, (0, 0), squircle_mask(144))
    sq_144.save(RES / "mipmap-xxhdpi" / "ic_launcher.webp", "WEBP", quality=92, method=6)

    rnd_144 = Image.new("RGBA", (144, 144), (0, 0, 0, 0))
    rnd_144.paste(legacy_sq, (0, 0), circle_mask(144))
    rnd_144.save(RES / "mipmap-xxhdpi" / "ic_launcher_round.webp", "WEBP", quality=92, method=6)

    sheet = Image.new("RGBA", (1280, 420), (241, 245, 252, 255))
    ImageDraw.Draw(sheet).rectangle((640, 0, 1280, 420), fill=(11, 17, 32, 255))

    tile_256 = full.resize((256, 256), Image.Resampling.LANCZOS)
    sq_256 = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    sq_256.paste(tile_256, (0, 0), squircle_mask(256))
    cir_256 = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    cir_256.paste(tile_256, (0, 0), circle_mask(256))

    mono_bg = Image.new("RGBA", (256, 256), (219, 234, 254, 255))
    mono_fg = draw_prism_foreground(512, scale=1.24, monochrome=True).resize((256, 256), Image.Resampling.LANCZOS)
    tint = Image.new("RGBA", (256, 256), (30, 64, 175, 255))
    tint.putalpha(mono_fg.getchannel("A"))
    mono_comp = Image.alpha_composite(mono_bg, tint)
    mono_tile = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    mono_tile.paste(mono_comp, (0, 0), squircle_mask(256))

    sheet.alpha_composite(sq_256, (60, 82))
    sheet.alpha_composite(cir_256, (356, 82))
    sheet.alpha_composite(sq_256, (680, 82))
    sheet.alpha_composite(mono_tile, (976, 82))
    sheet.save(DOCS_ASSETS / "icon_sheet.png", optimize=True)
    print("Saved:", DOCS_ASSETS / "icon_sheet.png")


if __name__ == "__main__":
    main()
