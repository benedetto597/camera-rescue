#!/usr/bin/env python3
"""
Deterministic Google Play Store asset generator, validator, and optional
screenshot framer for Rescue Cam: Sensor Recovery.

Generates:
  - docs/play-store-assets/icon-512x512.png (512x512, 32-bit RGBA PNG, < 1 MB)
  - docs/play-store-assets/feature-graphic-1024x500.png (1024x500, 32-bit RGBA PNG, < 15 MB)

Strictly renders ic_launcher_background.xml + ic_launcher_foreground.xml without
modifying Java/manifest files and enforces zero third-party trademarks.
"""

from __future__ import annotations

import argparse
import base64
import html
import re
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
from pathlib import Path
from typing import Iterable

from PIL import Image

ANDROID_NS = "{http://schemas.android.com/apk/res/android}"

PROJECT_ROOT = Path(__file__).resolve().parent.parent
DRAWABLE_DIR = PROJECT_ROOT / "app" / "src" / "main" / "res" / "drawable"
BG_XML_PATH = DRAWABLE_DIR / "ic_launcher_background.xml"
FG_XML_PATH = DRAWABLE_DIR / "ic_launcher_foreground.xml"
ASSETS_DIR = PROJECT_ROOT / "docs" / "play-store-assets"
ICON_OUTPUT = ASSETS_DIR / "icon-512x512.png"
FEATURE_OUTPUT = ASSETS_DIR / "feature-graphic-1024x500.png"

BROWSER_CANDIDATES = [
    Path(r"C:\Program Files\Google\Chrome\Application\chrome.exe"),
    Path(r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe"),
]

FORBIDDEN_TRADEMARK_PATTERN = re.compile(
    r"\b(samsung|galaxy|one\s*ui|s23|google|android)\b", re.IGNORECASE
)

FEATURE_TEXT_CONTENT = {
    "eyebrow": "CAMERA2 DIAGNOSTIC & RECOVERY",
    "title_line1": "Rescue Cam:",
    "title_line2": "Sensor Recovery",
    "subtitle": (
        "Isolate healthy lenses, bypass faulty sensors, "
        "and capture photos & video 100% offline."
    ),
    "badges": [
        "Sensor Diagnostics",
        "Native Camera2",
        "100% Offline",
    ],
    "status_pill": "SENSOR ISOLATION READY",
}


def find_browser() -> Path:
    """Locate a Chromium-based browser executable for headless rendering."""
    for candidate in BROWSER_CANDIDATES:
        if candidate.is_file():
            return candidate
    raise FileNotFoundError(
        "No supported headless browser found (checked Chrome and Edge)."
    )


def assert_trademark_free(texts: Iterable[str]) -> None:
    """Fail immediately if any graphic copy contains forbidden trademarks."""
    for text in texts:
        match = FORBIDDEN_TRADEMARK_PATTERN.search(text)
        if match:
            raise ValueError(
                f"Trademark policy violation detected in graphic text: '{match.group(0)}' in '{text}'"
            )


def parse_vector_paths(xml_path: Path) -> list[str]:
    """Parse Android vector XML <path> elements verbatim into SVG <path> tags."""
    if not xml_path.is_file():
        raise FileNotFoundError(f"Missing vector drawable: {xml_path}")

    tree = ET.parse(xml_path)
    root = tree.getroot()
    svg_paths: list[str] = []

    for elem in root.iter():
        tag = elem.tag.split("}")[-1]
        if tag != "path":
            continue

        path_data = elem.attrib.get(f"{ANDROID_NS}pathData")
        if not path_data:
            continue

        fill_color = elem.attrib.get(f"{ANDROID_NS}fillColor", "none")
        stroke_color = elem.attrib.get(f"{ANDROID_NS}strokeColor")
        stroke_width = elem.attrib.get(f"{ANDROID_NS}strokeWidth")

        attrs = [
            f'd="{html.escape(path_data, quote=True)}"',
            f'fill="{html.escape(fill_color, quote=True)}"',
        ]
        if stroke_color:
            attrs.append(f'stroke="{html.escape(stroke_color, quote=True)}"')
        if stroke_width:
            attrs.append(f'stroke-width="{html.escape(stroke_width, quote=True)}"')

        svg_paths.append(f"<path {' '.join(attrs)} />")

    if not svg_paths:
        raise ValueError(f"No <path> elements parsed from {xml_path}")
    return svg_paths


def build_launcher_svg(width: int, height: int, view_box: str = "13 13 82 82") -> str:
    """Combine background and foreground vector paths in exact XML order."""
    bg_paths = parse_vector_paths(BG_XML_PATH)
    fg_paths = parse_vector_paths(FG_XML_PATH)
    joined_paths = "\n      ".join(bg_paths + fg_paths)
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" '
        f'width="{width}" height="{height}" viewBox="{view_box}">\n'
        f"      {joined_paths}\n"
        f"    </svg>"
    )


def render_html_to_png(
    html_content: str, width: int, height: int, output_path: Path
) -> None:
    """Render self-contained HTML via headless Chromium and crop exact RGBA PNG."""
    browser = find_browser()
    output_path.parent.mkdir(parents=True, exist_ok=True)

    with tempfile.TemporaryDirectory(prefix="rescuecam_assets_") as tmp_dir:
        tmp_path = Path(tmp_dir)
        html_file = tmp_path / "render.html"
        raw_png = tmp_path / "raw.png"
        html_file.write_text(html_content, encoding="utf-8")

        cmd = [
            str(browser),
            "--headless=new",
            "--disable-gpu",
            "--no-sandbox",
            "--hide-scrollbars",
            "--force-device-scale-factor=1",
            f"--window-size={width},{height + 200}",
            f"--screenshot={raw_png}",
            html_file.as_uri(),
        ]
        proc = subprocess.run(
            cmd,
            capture_output=True,
            text=True,
            timeout=60,
            check=False,
        )
        if proc.returncode != 0 or not raw_png.is_file():
            raise RuntimeError(
                f"Headless browser failed (exit={proc.returncode}): {proc.stderr.strip()}"
            )

        with Image.open(raw_png) as img:
            if img.width < width or img.height < height:
                raise RuntimeError(
                    f"Captured screenshot {img.size} is smaller than target {(width, height)}"
                )
            cropped = img.crop((0, 0, width, height)).convert("RGBA")
            cropped.save(output_path, format="PNG", optimize=True)


def generate_icon_asset(output_path: Path = ICON_OUTPUT) -> None:
    """Render 512x512 full-bleed Play Store icon from real adaptive XML vectors."""
    svg_markup = build_launcher_svg(512, 512, view_box="13 13 82 82")
    html_doc = f"""<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<style>
  html, body {{
    margin: 0;
    padding: 0;
    overflow: hidden;
    background: #0B0F19;
  }}
  #canvas {{
    position: fixed;
    top: 0;
    left: 0;
    width: 512px;
    height: 512px;
    overflow: hidden;
    background: #0B0F19;
  }}
  svg {{
    display: block;
    width: 512px;
    height: 512px;
  }}
</style>
</head>
<body>
  <div id="canvas">
    {svg_markup}
  </div>
</body>
</html>
"""
    render_html_to_png(html_doc, 512, 512, output_path)


def generate_feature_graphic(output_path: Path = FEATURE_OUTPUT) -> None:
    """Render 1024x500 Google Play Store feature graphic."""
    texts_to_check = [
        FEATURE_TEXT_CONTENT["eyebrow"],
        FEATURE_TEXT_CONTENT["title_line1"],
        FEATURE_TEXT_CONTENT["title_line2"],
        FEATURE_TEXT_CONTENT["subtitle"],
        *FEATURE_TEXT_CONTENT["badges"],
        FEATURE_TEXT_CONTENT["status_pill"],
    ]
    assert_trademark_free(texts_to_check)

    icon_svg = build_launcher_svg(232, 232, view_box="13 13 82 82")
    badges_html = "\n          ".join(
        f'<div class="badge">'
        f'<span class="dot {"emerald" if i == 2 else "cyan"}"></span>'
        f'<span>{html.escape(label)}</span>'
        f"</div>"
        for i, label in enumerate(FEATURE_TEXT_CONTENT["badges"])
    )

    html_doc = f"""<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<style>
  * {{
    box-sizing: border-box;
  }}
  html, body {{
    margin: 0;
    padding: 0;
    overflow: hidden;
    background: #070B12;
  }}
  #canvas {{
    position: fixed;
    top: 0;
    left: 0;
    width: 1024px;
    height: 500px;
    overflow: hidden;
    background: linear-gradient(135deg, #070B12 0%, #0C1424 55%, #080E1A 100%);
    font-family: "Segoe UI", system-ui, sans-serif;
    color: #F8FAFC;
  }}
  .grid-overlay {{
    position: absolute;
    inset: 0;
    background-image:
      linear-gradient(to right, rgba(56, 189, 248, 0.045) 1px, transparent 1px),
      linear-gradient(to bottom, rgba(56, 189, 248, 0.045) 1px, transparent 1px);
    background-size: 32px 32px;
  }}
  .glow-cyan {{
    position: absolute;
    right: -40px;
    top: -60px;
    width: 560px;
    height: 560px;
    border-radius: 50%;
    background: radial-gradient(circle, rgba(56, 189, 248, 0.16) 0%, rgba(56, 189, 248, 0.04) 42%, transparent 72%);
  }}
  .glow-emerald {{
    position: absolute;
    right: 70px;
    bottom: -110px;
    width: 360px;
    height: 360px;
    border-radius: 50%;
    background: radial-gradient(circle, rgba(16, 185, 129, 0.13) 0%, transparent 70%);
  }}
  .tick {{
    position: absolute;
    width: 18px;
    height: 18px;
    border-color: rgba(56, 189, 248, 0.28);
    border-style: solid;
    border-width: 0;
  }}
  .tick.tl {{ top: 32px; left: 32px; border-top-width: 2px; border-left-width: 2px; }}
  .tick.tr {{ top: 32px; right: 32px; border-top-width: 2px; border-right-width: 2px; }}
  .tick.bl {{ bottom: 32px; left: 32px; border-bottom-width: 2px; border-left-width: 2px; }}
  .tick.br {{ bottom: 32px; right: 32px; border-bottom-width: 2px; border-right-width: 2px; }}

  .safe-frame {{
    position: absolute;
    left: 64px;
    right: 64px;
    top: 56px;
    bottom: 56px;
    display: flex;
    align-items: center;
    justify-content: space-between;
  }}
  .left-col {{
    width: 550px;
    display: flex;
    flex-direction: column;
    justify-content: center;
    align-items: flex-start;
  }}
  .eyebrow-pill {{
    display: inline-flex;
    align-items: center;
    gap: 8px;
    padding: 6px 14px;
    border-radius: 999px;
    background: rgba(16, 185, 129, 0.12);
    border: 1px solid rgba(52, 211, 153, 0.32);
    color: #34D399;
    font-size: 12px;
    font-weight: 700;
    letter-spacing: 1.5px;
    text-transform: uppercase;
    margin-bottom: 18px;
  }}
  .eyebrow-dot {{
    width: 8px;
    height: 8px;
    border-radius: 50%;
    background: #10B981;
  }}
  .title {{
    margin: 0 0 14px 0;
    line-height: 1.08;
    letter-spacing: -0.5px;
  }}
  .title-line1 {{
    display: block;
    font-size: 54px;
    font-weight: 800;
    color: #F8FAFC;
  }}
  .title-line2 {{
    display: block;
    font-size: 46px;
    font-weight: 700;
    color: #38BDF8;
    margin-top: 2px;
  }}
  .subtitle {{
    margin: 0 0 24px 0;
    max-width: 510px;
    font-size: 18px;
    line-height: 1.45;
    color: #CBD5E1;
    font-weight: 400;
  }}
  .badges-row {{
    display: flex;
    align-items: center;
    gap: 10px;
    flex-wrap: nowrap;
  }}
  .badge {{
    display: inline-flex;
    align-items: center;
    gap: 8px;
    padding: 8px 14px;
    border-radius: 10px;
    background: #111C2D;
    border: 1px solid #263447;
    color: #E2E8F0;
    font-size: 13px;
    font-weight: 600;
    white-space: nowrap;
  }}
  .dot {{
    width: 7px;
    height: 7px;
    border-radius: 50%;
    flex-shrink: 0;
  }}
  .dot.cyan {{ background: #38BDF8; }}
  .dot.emerald {{ background: #10B981; }}

  .right-col {{
    width: 320px;
    height: 368px;
    position: relative;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
  }}
  .icon-stage {{
    position: relative;
    width: 312px;
    height: 312px;
    display: flex;
    align-items: center;
    justify-content: center;
  }}
  .reticle-outer {{
    position: absolute;
    width: 312px;
    height: 312px;
    border-radius: 50%;
    border: 1.5px dashed rgba(56, 189, 248, 0.18);
    top: 0;
    left: 0;
  }}
  .reticle-inner {{
    position: absolute;
    width: 274px;
    height: 274px;
    border-radius: 50%;
    border: 1.5px dashed rgba(16, 185, 129, 0.15);
    top: 19px;
    left: 19px;
  }}
  .icon-card {{
    position: relative;
    z-index: 2;
    width: 232px;
    height: 232px;
    border-radius: 46px;
    overflow: hidden;
    border: 1.5px solid rgba(56, 189, 248, 0.35);
    box-shadow: 0 18px 44px rgba(2, 132, 199, 0.22), 0 0 28px rgba(56, 189, 248, 0.12);
    background: #0B0F19;
  }}
  .icon-card svg {{
    display: block;
    width: 232px;
    height: 232px;
  }}
  .status-pill {{
    position: relative;
    z-index: 2;
    margin-top: 12px;
    display: inline-flex;
    align-items: center;
    gap: 8px;
    padding: 6px 14px;
    border-radius: 999px;
    background: rgba(17, 28, 45, 0.92);
    border: 1px solid #263447;
    color: #94A3B8;
    font-family: "Consolas", monospace;
    font-size: 11px;
    font-weight: 700;
    letter-spacing: 0.9px;
  }}
</style>
</head>
<body>
  <div id="canvas">
    <div class="grid-overlay"></div>
    <div class="glow-cyan"></div>
    <div class="glow-emerald"></div>
    <div class="tick tl"></div>
    <div class="tick tr"></div>
    <div class="tick bl"></div>
    <div class="tick br"></div>

    <div class="safe-frame">
      <div class="left-col">
        <div class="eyebrow-pill">
          <span class="eyebrow-dot"></span>
          <span>{html.escape(FEATURE_TEXT_CONTENT["eyebrow"])}</span>
        </div>
        <h1 class="title">
          <span class="title-line1">{html.escape(FEATURE_TEXT_CONTENT["title_line1"])}</span>
          <span class="title-line2">{html.escape(FEATURE_TEXT_CONTENT["title_line2"])}</span>
        </h1>
        <p class="subtitle">{html.escape(FEATURE_TEXT_CONTENT["subtitle"])}</p>
        <div class="badges-row">
          {badges_html}
        </div>
      </div>

      <div class="right-col">
        <div class="icon-stage">
          <div class="reticle-outer"></div>
          <div class="reticle-inner"></div>
          <div class="icon-card">
            {icon_svg}
          </div>
        </div>
        <div class="status-pill">
          <span class="dot emerald"></span>
          <span>{html.escape(FEATURE_TEXT_CONTENT["status_pill"])}</span>
        </div>
      </div>
    </div>
  </div>
</body>
</html>
"""
    render_html_to_png(html_doc, 1024, 500, output_path)


def _color_close(rgb: tuple[int, int, int], target: tuple[int, int, int], tol: int = 12) -> bool:
    return all(abs(rgb[i] - target[i]) <= tol for i in range(3))


def _luminance(rgb: tuple[int, int, int]) -> float:
    return 0.2126 * rgb[0] + 0.7152 * rgb[1] + 0.0722 * rgb[2]


def validate_icon(icon_path: Path = ICON_OUTPUT) -> list[str]:
    """Validate icon-512x512.png against Google Play & adaptive safe-zone rules."""
    if not icon_path.is_file():
        raise FileNotFoundError(f"Icon file missing: {icon_path}")

    size_bytes = icon_path.stat().st_size
    if not (0 < size_bytes < 1_048_576):
        raise AssertionError(
            f"Icon size {size_bytes} bytes outside required (0, 1048576) range"
        )

    with Image.open(icon_path) as img:
        if img.format != "PNG":
            raise AssertionError(f"Icon format must be PNG, got {img.format}")
        if img.size != (512, 512):
            raise AssertionError(f"Icon dimensions must be (512, 512), got {img.size}")
        if img.mode != "RGBA":
            raise AssertionError(f"Icon mode must be RGBA (32-bit), got {img.mode}")

        px = img.load()
        bg_target = (0x0B, 0x0F, 0x19)
        for cx, cy in [(2, 2), (509, 2), (2, 509), (509, 509)]:
            r, g, b, a = px[cx, cy]
            if a != 255:
                raise AssertionError(f"Corner ({cx},{cy}) not opaque: alpha={a}")
            if not _color_close((r, g, b), bg_target, tol=3):
                raise AssertionError(
                    f"Corner ({cx},{cy}) color {(r, g, b)} != #0B0F19"
                )

        # Safe-zone outer 24px border must not contain foreground stroke/badge/cross colors
        forbidden_border_colors = [
            (0x38, 0xBD, 0xF8),  # cyan stroke
            (0x10, 0xB9, 0x81),  # emerald badge/LED
            (0xFF, 0xFF, 0xFF),  # white cross
        ]
        for y in range(512):
            for x in range(512):
                if 24 <= x < 488 and 24 <= y < 488:
                    continue
                r, g, b, a = px[x, y]
                if a != 255:
                    raise AssertionError(
                        f"Icon border pixel ({x},{y}) not opaque: alpha={a}"
                    )
                for fc in forbidden_border_colors:
                    if _color_close((r, g, b), fc, tol=14):
                        raise AssertionError(
                            f"Foreground color leaked into outer 24px safe margin at ({x},{y}): {(r, g, b)}"
                        )

        # Interior presence of all key vector colors
        found = {"cyan": False, "glass": False, "emerald": False, "white": False}
        for y in range(24, 488):
            for x in range(24, 488):
                rgb = px[x, y][:3]
                if not found["cyan"] and _color_close(rgb, (0x38, 0xBD, 0xF8), tol=10):
                    found["cyan"] = True
                if not found["glass"] and _color_close(rgb, (0x02, 0x84, 0xC7), tol=10):
                    found["glass"] = True
                if not found["emerald"] and _color_close(rgb, (0x10, 0xB9, 0x81), tol=10):
                    found["emerald"] = True
                if not found["white"] and _color_close(rgb, (0xFF, 0xFF, 0xFF), tol=10):
                    found["white"] = True
                if all(found.values()):
                    break
            if all(found.values()):
                break

        missing_colors = [k for k, present in found.items() if not present]
        if missing_colors:
            raise AssertionError(
                f"Icon interior missing expected palette colors: {missing_colors}"
            )

    return [
        f"[PASS] {icon_path.relative_to(PROJECT_ROOT)}: 512x512 PNG RGBA (32-bit), "
        f"{size_bytes:,} bytes (< 1,048,576), opaque #0B0F19 corners, "
        f"24px safe-zone clear, all foreground palette colors verified."
    ]


def validate_feature_graphic(feature_path: Path = FEATURE_OUTPUT) -> list[str]:
    """Validate feature-graphic-1024x500.png dimensions, contrast, and safe margins."""
    if not feature_path.is_file():
        raise FileNotFoundError(f"Feature graphic missing: {feature_path}")

    size_bytes = feature_path.stat().st_size
    if not (0 < size_bytes < 15_728_640):
        raise AssertionError(
            f"Feature graphic size {size_bytes} bytes outside (0, 15728640) range"
        )

    with Image.open(feature_path) as img:
        if img.format != "PNG":
            raise AssertionError(f"Feature graphic format must be PNG, got {img.format}")
        if img.size != (1024, 500):
            raise AssertionError(
                f"Feature graphic dimensions must be (1024, 500), got {img.size}"
            )
        if img.mode != "RGBA":
            raise AssertionError(
                f"Feature graphic mode must be RGBA (32-bit), got {img.mode}"
            )

        px = img.load()
        for cx, cy in [(2, 2), (1021, 2), (2, 497), (1021, 497)]:
            r, g, b, a = px[cx, cy]
            if a != 255:
                raise AssertionError(
                    f"Feature corner ({cx},{cy}) not opaque: alpha={a}"
                )
            if not (r < 30 and g < 30 and b < 35):
                raise AssertionError(
                    f"Feature corner ({cx},{cy}) not dark obsidian: {(r, g, b)}"
                )

        # Outer 24px edge frame must have zero bright text pixels (luminance > 140)
        for y in range(500):
            for x in range(1024):
                if 24 <= x < 1000 and 24 <= y < 476:
                    continue
                r, g, b, a = px[x, y]
                if a != 255:
                    raise AssertionError(
                        f"Feature edge pixel ({x},{y}) not opaque: alpha={a}"
                    )
                if _luminance((r, g, b)) > 140:
                    raise AssertionError(
                        f"High-luminance element clipped into 24px edge margin at ({x},{y}): {(r, g, b)}"
                    )

        # Interior contrast & accent verification
        has_bright_title = False
        has_cyan = False
        has_emerald = False
        for y in range(24, 476):
            for x in range(24, 1000):
                rgb = px[x, y][:3]
                if not has_bright_title and _luminance(rgb) > 220:
                    has_bright_title = True
                if not has_cyan and _color_close(rgb, (0x38, 0xBD, 0xF8), tol=14):
                    has_cyan = True
                if not has_emerald and _color_close(rgb, (0x10, 0xB9, 0x81), tol=14):
                    has_emerald = True
                if has_bright_title and has_cyan and has_emerald:
                    break
            if has_bright_title and has_cyan and has_emerald:
                break

        if not (has_bright_title and has_cyan and has_emerald):
            raise AssertionError(
                f"Feature interior contrast check failed: title={has_bright_title}, cyan={has_cyan}, emerald={has_emerald}"
            )

    return [
        f"[PASS] {feature_path.relative_to(PROJECT_ROOT)}: 1024x500 PNG RGBA (32-bit), "
        f"{size_bytes:,} bytes (< 15,728,640), opaque obsidian corners, "
        f"24px margin safe, title/cyan/emerald contrast verified."
    ]


def validate_and_optionally_frame_screenshots(
    screenshots_dir: Path, frame: bool = False
) -> list[str]:
    """Validate phone screenshots against Google Play requirements and optionally frame them."""
    if not screenshots_dir.is_dir():
        raise FileNotFoundError(f"Screenshots directory not found: {screenshots_dir}")

    candidates = sorted(
        p
        for p in screenshots_dir.iterdir()
        if p.is_file() and p.suffix.lower() in {".png", ".jpg", ".jpeg"}
    )
    if not candidates:
        raise FileNotFoundError(
            f"No PNG/JPEG screenshots found in {screenshots_dir}"
        )

    framed_dir = ASSETS_DIR / "screenshots-framed"
    reports: list[str] = []

    for idx, src in enumerate(candidates, start=1):
        size_bytes = src.stat().st_size
        if size_bytes > 8 * 1024 * 1024:
            raise AssertionError(
                f"Screenshot {src.name} exceeds 8 MB limit ({size_bytes:,} bytes)"
            )
        with Image.open(src) as img:
            w, h = img.size
            fmt = img.format
            min_dim, max_dim = min(w, h), max(w, h)
            ratio = max_dim / min_dim
            if min_dim < 320 or max_dim > 3840:
                raise AssertionError(
                    f"Screenshot {src.name} dimensions {w}x{h} outside [320, 3840]"
                )
            if ratio > 2.0 + 1e-6:
                raise AssertionError(
                    f"Screenshot {src.name} aspect ratio {ratio:.2f}:1 exceeds Google Play 2:1 max"
                )
            reports.append(
                f"[PASS] Screenshot {src.name}: {w}x{h} {fmt}, ratio {ratio:.2f}:1, {size_bytes:,} bytes"
            )

        if frame:
            framed_out = framed_dir / f"framed-{idx:02d}-{src.stem}.png"
            mime = "image/png" if src.suffix.lower() == ".png" else "image/jpeg"
            b64 = base64.b64encode(src.read_bytes()).decode("ascii")
            data_uri = f"data:{mime};base64,{b64}"
            framed_html = f"""<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<style>
  * {{ box-sizing: border-box; }}
  html, body {{ margin: 0; padding: 0; overflow: hidden; background: #070B12; }}
  #canvas {{
    position: fixed; top: 0; left: 0; width: 1080px; height: 1920px; overflow: hidden;
    background: linear-gradient(160deg, #070B12 0%, #0C1424 55%, #080E1A 100%);
    font-family: "Segoe UI", system-ui, sans-serif;
    display: flex; flex-direction: column; align-items: center; justify-content: space-between;
    padding: 84px 72px 72px;
  }}
  .hdr {{ text-align: center; }}
  .eyebrow {{
    display: inline-block; padding: 8px 18px; border-radius: 999px;
    background: rgba(56, 189, 248, 0.14); border: 1px solid rgba(56, 189, 248, 0.35);
    color: #38BDF8; font-size: 20px; font-weight: 700; letter-spacing: 1.8px;
    text-transform: uppercase; margin-bottom: 22px;
  }}
  .title {{
    margin: 0; font-size: 52px; font-weight: 800; color: #F8FAFC; line-height: 1.15;
  }}
  .phone-bezel {{
    width: 780px; height: 1520px; border-radius: 56px; padding: 18px;
    background: #111C2D; border: 2px solid #263447;
    box-shadow: 0 30px 80px rgba(0, 0, 0, 0.65), 0 0 40px rgba(56, 189, 248, 0.12);
    display: flex; align-items: center; justify-content: center;
  }}
  .phone-bezel img {{
    width: 100%; height: 100%; object-fit: contain; border-radius: 40px;
    background: #070B12;
  }}
</style>
</head>
<body>
  <div id="canvas">
    <div class="hdr">
      <div class="eyebrow">Rescue Cam: Sensor Recovery</div>
      <h1 class="title">On-Device Sensor Diagnostics &amp; Capture</h1>
    </div>
    <div class="phone-bezel">
      <img src="{data_uri}" alt="App Screenshot" />
    </div>
  </div>
</body>
</html>
"""
            render_html_to_png(framed_html, 1080, 1920, framed_out)
            reports.append(
                f"[PASS] Framed screenshot generated: {framed_out.relative_to(PROJECT_ROOT)} (1080x1920 PNG)"
            )

    return reports


def main() -> int:
    parser = argparse.ArgumentParser(
        description="Generate and validate Google Play Store graphic assets."
    )
    parser.add_argument(
        "--validate-only",
        action="store_true",
        help="Validate existing icon and feature graphic without regenerating.",
    )
    parser.add_argument(
        "--screenshots",
        type=Path,
        default=None,
        help="Optional directory of phone screenshots to validate for Play Store.",
    )
    parser.add_argument(
        "--frame-screenshots",
        action="store_true",
        help="Also generate 1080x1920 dark framed Play Store screenshot cards.",
    )
    args = parser.parse_args()

    if not args.validate_only:
        generate_icon_asset(ICON_OUTPUT)
        generate_feature_graphic(FEATURE_OUTPUT)

    reports = []
    reports.extend(validate_icon(ICON_OUTPUT))
    reports.extend(validate_feature_graphic(FEATURE_OUTPUT))

    if args.screenshots is not None:
        reports.extend(
            validate_and_optionally_frame_screenshots(
                args.screenshots, frame=args.frame_screenshots
            )
        )

    for line in reports:
        print(line)
    print("ALL VALIDATIONS PASSED")
    return 0


if __name__ == "__main__":
    sys.exit(main())
