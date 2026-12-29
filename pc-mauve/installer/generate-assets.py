import math
import os
import struct
import subprocess
import sys
import tempfile
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter, ImageFont


def find_edge():
    candidates = [
        r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe",
        r"C:\Program Files\Microsoft\Edge\Application\msedge.exe",
        r"C:\Program Files\Google\Chrome\Application\chrome.exe",
    ]
    for p in candidates:
        if os.path.exists(p):
            return p
    return None


def render_svg_to_png(svg_path: Path, size: int = 1024) -> Image.Image:
    browser = find_edge()
    if not browser:
        raise RuntimeError("Microsoft Edge or Chrome is required to rasterize SVG assets.")

    svg_text = svg_path.read_text(encoding="utf-8")
    html = f"""<!doctype html>
<html>
<head>
<meta charset="utf-8">
<style>
  html, body {{
    margin: 0; padding: 0; width: {size}px; height: {size}px;
    background: transparent; overflow: hidden;
  }}
  svg {{
    width: {size}px; height: {size}px; display: block;
  }}
</style>
</head>
<body>{svg_text}</body>
</html>"""

    with tempfile.TemporaryDirectory() as tmp:
        tmp_path = Path(tmp)
        html_file = tmp_path / "icon.html"
        out_png = tmp_path / "icon.png"
        profile_dir = tmp_path / "profile"
        html_file.write_text(html, encoding="utf-8")

        cmd = [
            browser,
            "--headless=new",
            "--disable-gpu",
            "--hide-scrollbars",
            "--force-device-scale-factor=1",
            "--default-background-color=00000000",
            f"--user-data-dir={profile_dir}",
            f"--window-size={size},{size}",
            f"--screenshot={out_png}",
            html_file.as_uri(),
        ]
        subprocess.run(cmd, check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        img = Image.open(out_png).convert("RGBA")
        if img.size != (size, size):
            img = img.crop((0, 0, size, size))

    # Apply crisp super-sampled rounded rectangle alpha mask matching rx=26 on 108x108 viewBox
    # so corners are guaranteed 100% transparent and anti-aliased.
    scale = 4
    hi = size * scale
    radius = round((26.0 / 108.0) * hi)
    mask_hi = Image.new("L", (hi, hi), 0)
    draw = ImageDraw.Draw(mask_hi)
    draw.rounded_rectangle((0, 0, hi - 1, hi - 1), radius=radius, fill=255)
    mask = mask_hi.resize((size, size), Image.Resampling.LANCZOS)

    # Combine with existing alpha
    r, g, b, a = img.split()
    img = Image.merge("RGBA", (r, g, b, mask))
    return img


def make_bmp_dib_ico_entry(im: Image.Image) -> bytes:
    """Create a 32-bit RGBA DIB (no BITMAPFILEHEADER) with AND mask for classic Windows ICO compatibility."""
    im = im.convert("RGBA")
    w, h = im.size
    # BITMAPINFOHEADER (40 bytes): height is 2*h because of XOR + AND masks
    bih = struct.pack(
        "<IIIHHIIIIII",
        40,      # biSize
        w,       # biWidth
        h * 2,   # biHeight (XOR + AND)
        1,       # biPlanes
        32,      # biBitCount
        0,       # biCompression (BI_RGB)
        w * h * 4,
        0, 0, 0, 0,
    )
    # Pixel data is bottom-up BGRA
    px = im.tobytes("raw", "BGRA")
    row_bytes = w * 4
    xor_rows = b"".join(px[y * row_bytes:(y + 1) * row_bytes] for y in range(h - 1, -1, -1))

    # AND mask: 1 bit per pixel, rows padded to 4-byte boundary, bottom-up
    and_row_stride = ((w + 31) // 32) * 4
    and_rows = bytearray(and_row_stride * h)
    alpha = im.getchannel("A").tobytes()
    for y in range(h):
        src_y = h - 1 - y
        row_off = y * and_row_stride
        for x in range(w):
            if alpha[src_y * w + x] < 128:
                and_rows[row_off + (x >> 3)] |= (0x80 >> (x & 7))
    return bih + xor_rows + bytes(and_rows)


def write_windows_ico(master_rgba: Image.Image, out_path: Path):
    """Write a standards-compliant multi-resolution Windows ICO (BMP DIB <=128px, PNG for 256px)."""
    import io

    sizes = [16, 24, 32, 48, 64, 128, 256]
    entries = []
    for s in sizes:
        resized = master_rgba.resize((s, s), Image.Resampling.LANCZOS)
        if s >= 256:
            buf = io.BytesIO()
            resized.save(buf, format="PNG", optimize=True)
            data = buf.getvalue()
        else:
            data = make_bmp_dib_ico_entry(resized)
        entries.append((s, data))

    header = struct.pack("<HHH", 0, 1, len(entries))
    offset = 6 + 16 * len(entries)
    dir_bytes = bytearray()
    payload = bytearray()
    for s, data in entries:
        dim = 0 if s >= 256 else s
        dir_bytes += struct.pack("<BBBBHHII", dim, dim, 0, 0, 1, 32, len(data), offset)
        payload += data
        offset += len(data)

    out_path.write_bytes(header + bytes(dir_bytes) + bytes(payload))


def load_font(size: int, bold: bool = False):
    candidates = [
        r"C:\Windows\Fonts\seguisb.ttf" if bold else r"C:\Windows\Fonts\segoeui.ttf",
        r"C:\Windows\Fonts\segoeuib.ttf" if bold else r"C:\Windows\Fonts\segoeui.ttf",
        r"C:\Windows\Fonts\arialbd.ttf" if bold else r"C:\Windows\Fonts\arial.ttf",
    ]
    for p in candidates:
        if os.path.exists(p):
            return ImageFont.truetype(p, size)
    return ImageFont.load_default()


def generate_wizard_sidebar(master_rgba: Image.Image, out_path: Path, scale: int = 2):
    """Generate Mauve-branded Inno Setup wizard sidebar (164x314 @ 1x, 328x628 @ 2x)."""
    w, h = 164 * scale, 314 * scale
    img = Image.new("RGBA", (w, h), (11, 7, 10, 255))
    draw = ImageDraw.Draw(img)

    # Vertical tinted dark Mauve gradient (#1E131A -> #120B10 -> #0B070A)
    for y in range(h):
        t = y / max(1, h - 1)
        r = int(round(32 * (1 - t) + 11 * t))
        g = int(round(20 * (1 - t) + 7 * t))
        b = int(round(28 * (1 - t) + 10 * t))
        draw.line([(0, y), (w, y)], fill=(r, g, b, 255))

    # Subtle dusty-rose radial glow behind logo
    glow = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    gdraw = ImageDraw.Draw(glow)
    cx, cy = w // 2, int(h * 0.31)
    rad = int(w * 0.52)
    gdraw.ellipse((cx - rad, cy - rad, cx + rad, cy + rad), fill=(201, 166, 182, 42))
    glow = glow.filter(ImageFilter.GaussianBlur(radius=28 * scale))
    img = Image.alpha_composite(img, glow)

    # Place crisp Mauve icon
    icon_size = int(84 * scale)
    icon = master_rgba.resize((icon_size, icon_size), Image.Resampling.LANCZOS)
    ix = (w - icon_size) // 2
    iy = int(h * 0.17)
    img.alpha_composite(icon, (ix, iy))

    # Draw subtle typography & accent divider
    draw = ImageDraw.Draw(img)
    title_font = load_font(22 * scale, bold=True)
    sub_font = load_font(10 * scale, bold=False)

    title_text = "Mauve"
    tb = draw.textbbox((0, 0), title_text, font=title_font)
    tw = tb[2] - tb[0]
    ty = iy + icon_size + int(18 * scale)
    draw.text(((w - tw) // 2, ty), title_text, font=title_font, fill=(242, 233, 238, 255))

    sub_text = "Desktop Cinema"
    sb = draw.textbbox((0, 0), sub_text, font=sub_font)
    sw = sb[2] - sb[0]
    sy = ty + (tb[3] - tb[1]) + int(8 * scale)
    draw.text(((w - sw) // 2, sy), sub_text, font=sub_font, fill=(156, 132, 144, 255))

    # Subtle accent hairline near bottom
    line_y = int(h * 0.85)
    line_w = int(w * 0.38)
    draw.rounded_rectangle(
        ((w - line_w) // 2, line_y, (w + line_w) // 2, line_y + max(2, scale)),
        radius=scale,
        fill=(201, 166, 182, 95),
    )

    # Save as 24-bit BMP (universally supported by Inno Setup)
    img.convert("RGB").save(out_path, format="BMP")


def generate_wizard_small(master_rgba: Image.Image, out_path: Path, size: int = 110):
    """Generate crisp Mauve icon for Inno Setup header (PNG/BMP)."""
    # Save PNG with transparency (supported by Inno Setup 6.4+ modern wizard)
    # and also BMP on light header background if requested
    pad = max(4, size // 12)
    inner = size - pad * 2
    resized = master_rgba.resize((inner, inner), Image.Resampling.LANCZOS)
    if out_path.suffix.lower() == ".png":
        canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        canvas.alpha_composite(resized, (pad, pad))
        canvas.save(out_path, format="PNG")
    else:
        canvas = Image.new("RGBA", (size, size), (255, 255, 255, 255))
        canvas.alpha_composite(resized, (pad, pad))
        canvas.convert("RGB").save(out_path, format="BMP")


def main():
    script_dir = Path(__file__).resolve().parent
    project_dir = script_dir.parent
    svg_path = project_dir / "public" / "mauve-icon.svg"
    assets_dir = script_dir / "assets"
    assets_dir.mkdir(parents=True, exist_ok=True)

    print(f"Rendering {svg_path}...")
    master = render_svg_to_png(svg_path, size=1024)

    png_256 = assets_dir / "mauve-256.png"
    master.resize((256, 256), Image.Resampling.LANCZOS).save(png_256, format="PNG", optimize=True)

    ico_path = assets_dir / "mauve.ico"
    write_windows_ico(master, ico_path)

    sidebar_1x = assets_dir / "wizard-sidebar.bmp"
    sidebar_2x = assets_dir / "wizard-sidebar-200.bmp"
    generate_wizard_sidebar(master, sidebar_1x, scale=1)
    generate_wizard_sidebar(master, sidebar_2x, scale=2)

    small_png = assets_dir / "wizard-small.png"
    small_bmp = assets_dir / "wizard-small.bmp"
    generate_wizard_small(master, small_png, size=110)
    generate_wizard_small(master, small_bmp, size=110)

    print("Generated assets:")
    for p in [png_256, ico_path, sidebar_1x, sidebar_2x, small_png, small_bmp]:
        print(f"  {p.name}: {p.stat().st_size:,} bytes")


if __name__ == "__main__":
    main()
