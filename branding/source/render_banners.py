"""Renders banners.html with headless Chrome into branding/banners/. python branding/source/render_banners.py"""
import subprocess
import tempfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent
OUT = HERE.parent / "banners"
CHROME = r"C:\Program Files\Google\Chrome\Application\chrome.exe"
HEIGHTS = {"banner": 150, "h_features": 46, "h_settings": 46, "h_compat": 46, "h_faq": 46, "h_more": 46}


def render(item):
    name, height = item
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as tmp:
        shot = Path(tmp) / "shot.png"
        subprocess.run([CHROME, "--headless", "--disable-gpu", "--hide-scrollbars", "--force-device-scale-factor=2", "--default-background-color=00000000",
                        f"--user-data-dir={tmp}/chrome", "--window-size=800,400", f"--screenshot={shot}", f"{(HERE / 'banners.html').as_uri()}#{name}"],
                       check=True, capture_output=True, timeout=60)
        with Image.open(shot) as picture:  # Chrome hangs on very short windows, so it is cut afterwards.
            picture.crop((0, 0, 1600, height * 2)).save(OUT / f"{name}.png", optimize=True)


OUT.mkdir(parents=True, exist_ok=True)
with ThreadPoolExecutor(3) as pool:
    list(pool.map(render, HEIGHTS.items()))
print("wrote", OUT)
