"""Draws the Anvil icon. python branding/source/make_icon.py

Writes branding/icon/icon.svg, icon_<size>.png and anvil_logo.png, and the logo inside the mod.
"""
import subprocess
import tempfile
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "branding" / "icon"
CHROME = r"C:\Program Files\Google\Chrome\Application\chrome.exe"

HOT = ("#ffc53d", "#ff7a1f", "#dd2c12")
INK = "#1b0f0d"
ANVIL = "M120 170H462C440 226 392 256 330 260C300 264 292 290 300 316C307 338 345 344 376 352V396H136V352C167 344 205 338 212 316C220 290 206 264 176 260H120Z"
LINES = "".join(f'<rect x="{x}" y="{y}" width="{106 - x}" height="20"/>' for x, y in ((14, 170), (52, 205), (-8, 240)))
SVG = f"""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512">
<defs><linearGradient id="hot" x1="0" y1="0" x2=".5" y2="1"><stop offset="0" stop-color="{HOT[0]}"/><stop offset=".5" stop-color="{HOT[1]}"/><stop offset="1" stop-color="{HOT[2]}"/></linearGradient></defs>
<rect width="512" height="512" rx="104" fill="url(#hot)"/>
<g transform="translate(96 14) scale(.86) skewX(-12)" fill="{INK}">{LINES}<path d="{ANVIL}"/></g>
</svg>
"""

OUT.mkdir(parents=True, exist_ok=True)
(OUT / "icon.svg").write_text(SVG, encoding="utf-8", newline="\n")
with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as tmp:
    page = Path(tmp) / "icon.html"
    page.write_text(f'<style>body{{margin:0}}svg{{display:block;width:1024px;height:1024px}}</style>{SVG}', encoding="utf-8")
    subprocess.run([CHROME, "--headless", "--disable-gpu", f"--user-data-dir={tmp}/chrome", "--hide-scrollbars", "--default-background-color=00000000",
                    "--window-size=1024,1024", f"--screenshot={Path(tmp) / 'icon.png'}", page.as_uri()], check=True, capture_output=True, timeout=60)
    icon = Image.open(Path(tmp) / "icon.png").convert("RGBA")
for size in (32, 64, 128, 256, 512, 1024):
    icon.resize((size, size), Image.LANCZOS).save(OUT / f"icon_{size}.png", optimize=True)
logo = icon.resize((512, 512), Image.LANCZOS)
for path in (OUT / "anvil_logo.png", ROOT / "forge-26.1.2" / "src" / "main" / "resources" / "anvil_logo.png"):
    logo.save(path, optimize=True)
print("wrote", OUT)
