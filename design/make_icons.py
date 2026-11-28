#!/usr/bin/env python3
"""Membuat PNG ikon aplikasi dari gambar SVG orisinal di bawah. Jalankan dari akar repo."""
import pathlib
from playwright.sync_api import sync_playwright

# Kanvas 108x108 mengikuti ikon adaptif Android; isi penting berada di lingkaran tengah 66.
BACKGROUND = '''<defs><linearGradient id="bg" x1="0" y1="0" x2="1" y2="1">
<stop offset="0" stop-color="#2BBBAD"/><stop offset="1" stop-color="#00564D"/></linearGradient></defs>
<rect width="108" height="108" fill="url(#bg)"/>'''

FOREGROUND = '''
<rect x="21" y="35" width="66" height="38" rx="10" fill="#000" opacity="0.22" transform="translate(0 3)"/>
<rect x="21" y="35" width="66" height="38" rx="10" fill="#263238"/>
<rect x="40" y="40" width="29" height="25" rx="2.5" fill="#B2F2E9"/>
<path d="M25.5 48h4v-4h4v4h4v4h-4v4h-4v-4h-4v-4z" fill="#ECEFF1"/>
<circle cx="80.5" cy="48" r="3.1" fill="#ECEFF1"/>
<circle cx="76" cy="56" r="3.1" fill="#ECEFF1"/>
<rect x="46" y="68" width="7" height="2.4" rx="1.2" fill="#78909C"/>
<rect x="56" y="68" width="7" height="2.4" rx="1.2" fill="#78909C"/>
<path d="M62 62 L75 76" stroke="#FFB74D" stroke-width="6.5" stroke-linecap="round"/>
<circle cx="55" cy="54" r="12.5" fill="#FFFFFF" fill-opacity="0.35" stroke="#FFB74D" stroke-width="4.5"/>
<path d="M49 50 a8 8 0 0 1 6 -4" stroke="#FFFFFF" stroke-width="2" fill="none" stroke-linecap="round"/>
'''


def svg(size, body, view="0 0 108 108"):
    return f'<svg xmlns="http://www.w3.org/2000/svg" width="{size}" height="{size}" viewBox="{view}">{body}</svg>'


def render(page, markup, size, path):
    path.parent.mkdir(parents=True, exist_ok=True)
    page.set_viewport_size({"width": size, "height": size})
    page.set_content(f'<body style="margin:0;background:transparent">{markup}</body>')
    page.screenshot(path=str(path), omit_background=True)


res = pathlib.Path("app/src/main/res")
with sync_playwright() as p:
    browser = p.chromium.launch()
    page = browser.new_page()
    for name, scale in {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}.items():
        # ikon lama (Android 7.x): kotak membulat dari bagian tengah kanvas
        size = int(48 * scale)
        clip = '<clipPath id="r"><rect x="18" y="18" width="72" height="72" rx="16"/></clipPath>'
        body = f'{clip}<g clip-path="url(#r)">{BACKGROUND}{FOREGROUND}</g>'
        render(page, svg(size, body, "16 16 76 76"), size, res / f"mipmap-{name}/ic_launcher.png")
        layer = int(108 * scale)
        render(page, svg(layer, BACKGROUND), layer, res / f"mipmap-{name}/ic_background.png")
        render(page, svg(layer, FOREGROUND), layer, res / f"mipmap-{name}/ic_foreground.png")
    browser.close()
