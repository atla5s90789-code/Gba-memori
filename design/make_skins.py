#!/usr/bin/env python3
"""Membuat paket skin bawaan. Semua gambar disusun dari bentuk SVG buatan sendiri.

Jalankan: python3 design/make_skins.py   (perlu Playwright untuk Python dan Pillow)
"""
import io, math, os, random
from PIL import Image
from playwright.sync_api import sync_playwright

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'app', 'src', 'main', 'assets', 'skins')

PACKS = {
    'bahari': dict(top='#1F6F8B', bottom='#0D2F4A', rim='#E8B84A', glyph='#FFF3D6', hot='#F2A93B', hotglyph='#17283A'),
    'antariksa': dict(top='#4A3C8C', bottom='#17123A', rim='#9FD8FF', glyph='#EAF6FF', hot='#7CE0FF', hotglyph='#12103A'),
    'rimba': dict(top='#5E7A3A', bottom='#27391F', rim='#D9A566', glyph='#FBF1DA', hot='#F0C75E', hotglyph='#243018'),
    'neon': dict(top='#2A1450', bottom='#0C0620', rim='#FF4FD8', glyph='#8CF8FF', hot='#FF4FD8', hotglyph='#14062A'),
}

def grad(i, a, b):
    return f'<linearGradient id="{i}" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="{a}"/><stop offset="1" stop-color="{b}"/></linearGradient>'

def text(x, y, s, size, color):
    return (f'<text x="{x}" y="{y}" font-family="DejaVu Sans, sans-serif" font-weight="bold" font-size="{size}" '
            f'fill="{color}" text-anchor="middle" dominant-baseline="central">{s}</text>')

def star(x, y, r, color, opacity=1.0):
    pts = []
    for i in range(8):
        a = math.pi / 4 * i - math.pi / 2
        q = r if i % 2 == 0 else r * 0.35
        pts.append(f'{x + q * math.cos(a):.1f},{y + q * math.sin(a):.1f}')
    return f'<polygon points="{" ".join(pts)}" fill="{color}" opacity="{opacity}"/>'

def leaf(x, y, size, angle, color):
    return (f'<g transform="translate({x} {y}) rotate({angle})"><path d="M0 0 C{size*.3} {-size*.55} {size*.8} {-size*.45} {size} 0 '
            f'C{size*.8} {size*.45} {size*.3} {size*.55} 0 0Z" fill="{color}"/>'
            f'<path d="M{size*.08} 0H{size*.85}" stroke="#2E3F20" stroke-width="{size*.05}" opacity=".7"/></g>')

# ---------- tombol ----------

def round_button(name, label, down):
    p = PACKS[name]
    fill = p['hot'] if down else 'url(#f)'
    ink = p['hotglyph'] if down else p['glyph']
    s = f'<defs>{grad("f", p["top"], p["bottom"])}</defs>'
    if name == 'bahari':  # kemudi kapal
        for i in range(8):
            a = math.pi / 4 * i + math.pi / 8
            x, y = 128 + 117 * math.cos(a), 128 + 117 * math.sin(a)
            s += f'<circle cx="{x:.1f}" cy="{y:.1f}" r="10" fill="{p["rim"]}"/>'
        s += f'<circle cx="128" cy="128" r="108" fill="{p["rim"]}"/><circle cx="128" cy="128" r="94" fill="{fill}"/>'
        s += f'<circle cx="128" cy="128" r="76" fill="none" stroke="{p["rim"]}" stroke-width="3" opacity=".65"/>'
    elif name == 'antariksa':
        s += f'<circle cx="128" cy="128" r="112" fill="{fill}" stroke="{p["rim"]}" stroke-width="6"/>'
        s += f'<ellipse cx="128" cy="128" rx="121" ry="43" fill="none" stroke="{p["rim"]}" stroke-width="4" opacity=".55" transform="rotate(-24 128 128)"/>'
        s += '<circle cx="224" cy="70" r="13" fill="#FFB36B"/>' + star(72, 66, 15, '#FFFFFF', .9) + star(180, 196, 10, '#FFFFFF', .8)
    elif name == 'rimba':  # irisan kayu dan daun
        s += f'<circle cx="128" cy="128" r="113" fill="{p["rim"]}"/><circle cx="128" cy="128" r="99" fill="{fill}"/>'
        for r in (84, 66):
            s += f'<circle cx="128" cy="128" r="{r}" fill="none" stroke="{p["rim"]}" stroke-width="2.5" opacity=".35"/>'
        s += leaf(172, 52, 68, -22, '#8FBF4D') + leaf(176, 56, 50, 36, '#6E9E3B')
    else:  # neon
        s += f'<circle cx="128" cy="128" r="110" fill="{fill}"/>'
        for w, o in ((24, .14), (14, .28), (6, 1)):
            s += f'<circle cx="128" cy="128" r="108" fill="none" stroke="{p["rim"]}" stroke-width="{w}" opacity="{o}"/>'
        s += '<circle cx="128" cy="128" r="88" fill="none" stroke="#45E6FF" stroke-width="4" opacity=".9"/>'
    s += text(128, 130, label, 92 if len(label) == 1 else 76, ink)
    return s, 256, 256

def pill(name, w, h, down, content):
    p = PACKS[name]
    fill = p['hot'] if down else 'url(#f)'
    r = h / 2 - 6
    s = f'<defs>{grad("f", p["top"], p["bottom"])}</defs>'
    if name == 'neon':
        for width, o in ((12, .22), (5, 1)):
            s += f'<rect x="7" y="7" width="{w-14}" height="{h-14}" rx="{r}" fill="{fill if width == 12 else "none"}" stroke="{p["rim"]}" stroke-width="{width}" opacity="{o if width == 12 else 1}"/>'
        s = s.replace(f'fill="{fill}" stroke="{p["rim"]}" stroke-width="12" opacity="0.22"', f'fill="{fill}" stroke="{p["rim"]}" stroke-width="12" stroke-opacity="0.22"')
    else:
        corner = r if name != 'rimba' else r * 0.62
        s += f'<rect x="5" y="5" width="{w-10}" height="{h-10}" rx="{corner}" fill="{fill}" stroke="{p["rim"]}" stroke-width="6"/>'
    if name == 'bahari':  # paku kuningan dan garis ombak
        s += f'<circle cx="22" cy="{h/2}" r="5" fill="{p["rim"]}"/><circle cx="{w-22}" cy="{h/2}" r="5" fill="{p["rim"]}"/>'
        wave = f'M40 {h-19}' + ' q 13 -9 26 0' * int((w - 80) / 26)
        s += f'<path d="{wave}" fill="none" stroke="{p["rim"]}" stroke-width="3" opacity=".5"/>'
    elif name == 'antariksa':
        s += star(26, h * .36, 9, '#FFFFFF', .85) + star(w - 24, h * .66, 7, '#FFFFFF', .7) + f'<circle cx="{w-38}" cy="{h*.28}" r="3" fill="#FFFFFF" opacity=".7"/>'
    elif name == 'rimba':
        s += leaf(w - 46, 14, 32, -18, '#8FBF4D')
    elif name == 'neon':
        s += f'<path d="M30 {h-19}H{w-30}" stroke="#45E6FF" stroke-width="3" opacity=".75"/>'
    ink = p['hotglyph'] if down else p['glyph']
    return s + content(ink), w, h

def command_button(name, label, kind, h):
    def content(ink):
        y, r, x = h / 2, h * 0.2, 62
        def tri(a, b, c):
            return f'<polygon points="{a[0]},{a[1]} {b[0]},{b[1]} {c[0]},{c[1]}" fill="{ink}"/>'
        def box(x1, y1, x2, y2):
            return f'<rect x="{x1}" y="{y1}" width="{x2-x1}" height="{y2-y1}" fill="{ink}"/>'
        if kind == 'fast':
            icon = tri((x-r, y-r), (x, y), (x-r, y+r)) + tri((x, y-r), (x+r, y), (x, y+r))
        elif kind == 'rewind':
            icon = tri((x+r, y-r), (x, y), (x+r, y+r)) + tri((x, y-r), (x-r, y), (x, y+r))
        elif kind == 'save':
            icon = box(x-r, y+r*.65, x+r, y+r) + box(x-r*.22, y-r, x+r*.22, y-r*.1) + tri((x-r*.7, y-r*.15), (x+r*.7, y-r*.15), (x, y+r*.5))
        elif kind == 'load':
            icon = box(x-r, y+r*.65, x+r, y+r) + box(x-r*.22, y-r*.45, x+r*.22, y+r*.45) + tri((x-r*.7, y-r*.35), (x+r*.7, y-r*.35), (x, y-r))
        else:
            icon = ''.join(box(x-r, y+i*r*.7-r*.16, x+r, y+i*r*.7+r*.16) for i in (-1, 0, 1))
        size = 36 if len(label) <= 5 else 32
        return icon + text(170, y + 1, label, size, ink)
    return pill(name, 288, h, False, content)

def dpad(name):
    p = PACKS[name]
    cross = 'M134 8H250Q262 8 262 20V122H364Q376 122 376 134V250Q376 262 364 262H262V364Q262 376 250 376H134Q122 376 122 364V262H20Q8 262 8 250V134Q8 122 20 122H122V20Q122 8 134 8Z'
    s = f'<defs>{grad("f", p["top"], p["bottom"])}</defs>'
    if name == 'neon':
        s += f'<path d="{cross}" fill="url(#f)" stroke="{p["rim"]}" stroke-width="14" stroke-opacity=".25"/><path d="{cross}" fill="none" stroke="{p["rim"]}" stroke-width="5"/>'
    else:
        s += f'<path d="{cross}" fill="url(#f)" stroke="{p["rim"]}" stroke-width="9" stroke-linejoin="round"/>'
    for cx, cy, a in ((192, 60, 0), (324, 192, 90), (192, 324, 180), (60, 192, 270)):
        s += f'<polygon points="0,-30 29,20 -29,20" fill="{p["glyph"]}" transform="translate({cx} {cy}) rotate({a})"/>'
    if name == 'bahari':  # mawar kompas
        s += f'<circle cx="192" cy="192" r="50" fill="none" stroke="{p["rim"]}" stroke-width="4"/>'
        s += star(192, 192, 46, p['rim']) + f'<g transform="rotate(45 192 192)">{star(192, 192, 30, p["glyph"], .85)}</g>'
        s += '<circle cx="192" cy="192" r="7" fill="#0D2F4A"/>'
    elif name == 'antariksa':
        s += '<circle cx="192" cy="192" r="28" fill="#FFB36B"/><ellipse cx="192" cy="192" rx="52" ry="14" fill="none" stroke="#9FD8FF" stroke-width="6" transform="rotate(-20 192 192)"/>'
    elif name == 'rimba':
        for a in (0, 90, 180, 270):
            s += leaf(192, 192, 52, a + 45, '#8FBF4D')
        s += f'<circle cx="192" cy="192" r="13" fill="{p["rim"]}"/>'
    else:
        s += '<rect x="164" y="164" width="56" height="56" rx="8" fill="none" stroke="#45E6FF" stroke-width="6" transform="rotate(45 192 192)"/>'
    return s, 384, 384

# ---------- latar ----------

def waves(y, amp, length, color, w, h, shift=0):
    d = f'M{-length + shift} {y}' + f' q {length/4} {-amp} {length/2} 0 t {length/2} 0' * (w // length + 3)
    return f'<path d="{d} V{h} H{-length}Z" fill="{color}"/>'

def stars(rng, count, w, h, color='#FFFFFF'):
    s = ''
    for _ in range(count):
        s += f'<circle cx="{rng.uniform(0, w):.0f}" cy="{rng.uniform(0, h):.0f}" r="{rng.uniform(.7, 2.2):.1f}" fill="{color}" opacity="{rng.uniform(.35, .95):.2f}"/>'
    return s

def pine(x, base, height, color):
    s = ''
    for i, f in enumerate((1.0, .78, .56)):
        top = base - height + i * height * .0
        y = base - height * (.0 + .27 * i)
        half = height * .27 * f
        s += f'<polygon points="{x},{y - height * .46} {x - half},{y} {x + half},{y}" fill="{color}"/>'
    return s

def scene(name):
    """Latar 1280x576."""
    w, h = 1280, 576
    rng = random.Random(hash_of(name))
    if name == 'bahari':
        s = f'<defs>{grad("sky", "#123A63", "#E98A55")}</defs><rect width="{w}" height="{h}" fill="url(#sky)"/>'
        s += stars(rng, 60, w, 180) + '<circle cx="905" cy="300" r="88" fill="#FFD27A"/>'
        # pulau dengan pohon kelapa
        s += '<path d="M110 372 Q235 265 380 372Z" fill="#1B4A4A"/><path d="M250 322 Q262 268 244 226" stroke="#14383A" stroke-width="10" fill="none"/>'
        for ex, ey, lift in ((-88, 26, 38), (-72, -14, 40), (-30, -40, 24), (86, 30, 40), (74, -12, 40), (30, -38, 22)):
            # pelepah: melengkung naik lalu menjuntai
            s += (f'<path d="M244 226 Q{244 + ex * .5:.0f} {226 - lift - 12} {244 + ex} {226 + ey} '
                  f'Q{244 + ex * .5:.0f} {226 - lift + 12} 244 230Z" fill="#1F5A47"/>')
        s += '<circle cx="237" cy="233" r="7" fill="#3A2630"/><circle cx="251" cy="234" r="7" fill="#3A2630"/>'
        # perahu layar polos
        s += ('<g transform="translate(610 335)"><path d="M0 40H150L126 74H28Z" fill="#3A2630"/><path d="M76 40V-95" stroke="#3A2630" stroke-width="6"/>'
              '<path d="M68 -88 Q20 -30 14 28H68Z" fill="#F6E7C8"/><path d="M85 -74 Q132 -20 138 28H85Z" fill="#E9D3A8"/></g>')
        s += waves(380, 18, 160, '#1D6A80', w, h) + waves(428, 22, 200, '#155470', w, h, 70) + waves(488, 24, 240, '#0E3D5A', w, h, 20)
        s += '<path d="M70 548 Q300 470 520 535 T980 520 T1230 470" fill="none" stroke="#F2D9A0" stroke-width="4" stroke-dasharray="4 16" stroke-linecap="round" opacity=".7"/>'
        s += f'<g transform="translate(1135 105)" opacity=".55"><circle r="62" fill="none" stroke="#F6D88A" stroke-width="4"/>{star(0, 0, 76, "#F6D88A")}<g transform="rotate(45)">{star(0, 0, 48, "#FFF3D6")}</g></g>'
    elif name == 'antariksa':
        s = f'<defs>{grad("sky", "#0A0824", "#33205E")}<radialGradient id="n"><stop offset="0" stop-color="#7B4BC4" stop-opacity=".55"/><stop offset="1" stop-color="#7B4BC4" stop-opacity="0"/></radialGradient></defs><rect width="{w}" height="{h}" fill="url(#sky)"/>'
        s += '<ellipse cx="360" cy="250" rx="420" ry="190" fill="url(#n)"/>' + stars(rng, 260, w, h)
        s += '<circle cx="985" cy="195" r="112" fill="#E88F66"/><path d="M885 160 Q985 195 1092 150 M880 222 Q990 258 1088 225" stroke="#F4B183" stroke-width="20" fill="none" opacity=".75"/>'
        s += '<ellipse cx="985" cy="205" rx="200" ry="40" fill="none" stroke="#C9E8FF" stroke-width="10" transform="rotate(-14 985 205)" opacity=".8"/>'
        s += '<circle cx="230" cy="135" r="44" fill="#C9CCE8"/><circle cx="215" cy="122" r="10" fill="#A8ABCB"/><circle cx="246" cy="150" r="7" fill="#A8ABCB"/>'
        s += '<path d="M0 500 Q300 430 640 505 T1280 480 V576 H0Z" fill="#221848"/><path d="M0 540 Q380 492 760 548 T1280 535 V576 H0Z" fill="#150F31"/>'
        for x, y, r in ((560, 90, 14), (760, 360, 10), (120, 330, 11), (1190, 80, 12)):
            s += star(x, y, r, '#FFFFFF')
    elif name == 'rimba':
        s = f'<defs>{grad("sky", "#2B3F52", "#D99A5B")}</defs><rect width="{w}" height="{h}" fill="url(#sky)"/>'
        s += '<circle cx="990" cy="160" r="70" fill="#FFE9B8" opacity=".95"/>' + stars(rng, 35, w, 150)
        s += '<path d="M0 390 L230 215 L420 350 L650 190 L900 370 L1090 255 L1280 370 V576 H0Z" fill="#536A55"/>'
        for base, height, color, step in ((440, 130, '#3A5238', 56), (505, 165, '#27391F', 74), (590, 205, '#162414', 98)):
            x = rng.uniform(-20, 20)
            while x < w + 40:
                s += pine(x, base, height * rng.uniform(.75, 1.15), color)
                x += step * rng.uniform(.75, 1.2)
            s += f'<rect y="{base - 12}" width="{w}" height="{h - base + 12}" fill="{color}"/>'
        for _ in range(45):
            x, y = rng.uniform(0, w), rng.uniform(330, 560)
            s += f'<circle cx="{x:.0f}" cy="{y:.0f}" r="9" fill="#FFE27A" opacity=".18"/><circle cx="{x:.0f}" cy="{y:.0f}" r="2.8" fill="#FFF3B0"/>'
    else:
        s = f'<defs>{grad("sky", "#10062C", "#5B1A6E")}{grad("sun", "#FFD36B", "#FF4FA0")}</defs><rect width="{w}" height="{h}" fill="url(#sky)"/>'
        s += stars(rng, 90, w, 220) + '<circle cx="640" cy="300" r="150" fill="url(#sun)"/>'
        for i in range(6):
            s += f'<rect x="480" y="{292 + i * 22}" width="320" height="{4 + i * 2}" fill="#46145F"/>'
        for side in (0, 1):
            x = 0
            while x < 410:
                bw, bh = rng.uniform(55, 95), rng.uniform(70, 215)
                left = x if side == 0 else w - x - bw
                s += f'<rect x="{left:.0f}" y="{380 - bh:.0f}" width="{bw:.0f}" height="{bh:.0f}" fill="#170B38" stroke="#7B2D91" stroke-width="2"/>'
                for wy in range(int(380 - bh) + 14, 366, 24):
                    for wx in range(int(left) + 10, int(left + bw) - 12, 18):
                        if rng.random() < .4:
                            s += f'<rect x="{wx}" y="{wy}" width="7" height="10" fill="{rng.choice(["#8CF8FF", "#FF9AE8", "#FFE08A"])}"/>'
                x += bw + 6
        s += '<rect y="380" width="1280" height="196" fill="#12062A"/>'
        for i in range(-16, 17):
            s += f'<path d="M{640 + i * 28} 380 L{640 + i * 190} 576" stroke="#FF4FD8" stroke-width="2" opacity=".7"/>'
        for y in (381, 394, 412, 436, 468, 510, 562):
            s += f'<path d="M0 {y}H1280" stroke="#45E6FF" stroke-width="2" opacity=".6"/>'
    return s, w, h

def hash_of(name):
    return sum(ord(c) * (i + 1) for i, c in enumerate(name))

def header(name):
    p = PACKS[name]
    s = f'<defs>{grad("f", p["top"], p["bottom"])}</defs><rect width="1280" height="120" fill="url(#f)"/>'
    rng = random.Random(hash_of(name) + 1)
    if name == 'bahari':
        s += waves(86, 10, 80, '#FFFFFF14', 1280, 120) + waves(100, 10, 96, '#00000030', 1280, 120, 30)
    elif name == 'antariksa':
        s += stars(rng, 110, 1280, 120)
    elif name == 'rimba':
        for i in range(34):
            s += leaf(i * 39, 118, rng.uniform(26, 48), rng.uniform(-125, -55), rng.choice(['#6E9E3B', '#4F7A30', '#8FBF4D']))
    else:
        for x in range(0, 1281, 40):
            s += f'<path d="M{x} 84 L{(x - 640) * 1.25 + 640} 120" stroke="#45E6FF" stroke-width="1.5" opacity=".45"/>'
        s += '<path d="M0 84H1280M0 100H1280" stroke="#45E6FF" stroke-width="1.5" opacity=".45"/>'
    s += f'<rect y="114" width="1280" height="6" fill="{p["rim"]}"/>'
    return s, 1280, 120

def ui_button(name, primary):
    """Dipotong sembilan bagian di aplikasi, jadi hiasan hanya di tepi."""
    p = PACKS[name]
    top, bottom = (p['top'], p['bottom'])
    if primary:
        top, bottom = {'bahari': ('#D9822B', '#9A4A18'), 'antariksa': ('#2D7FD3', '#1B3F8F'),
                       'rimba': ('#B57A32', '#714418'), 'neon': ('#D0249F', '#6B1273')}[name]
    s = f'<defs>{grad("f", top, bottom)}</defs>'
    s += f'<rect x="3" y="3" width="378" height="122" rx="26" fill="url(#f)" stroke="{p["rim"]}" stroke-width="6"/>'
    s += '<rect x="14" y="13" width="356" height="102" rx="17" fill="none" stroke="#FFFFFF" stroke-width="2" opacity=".22"/>'
    return s, 384, 128

def game_frame(name):
    """Latar di sekitar layar game: gelap, hiasan di samping."""
    inner, w, h = scene(name)
    return (inner + '<rect width="1280" height="576" fill="#000000" opacity=".5"/>'
            f'<rect x="206" y="-8" width="868" height="592" fill="#000000" stroke="{PACKS[name]["rim"]}" stroke-width="5"/>'), w, h

def menu_back(name):
    inner, w, h = scene(name)
    return inner + '<rect width="1280" height="576" fill="#000000" opacity=".55"/>', w, h

def search_icon(name):
    p = PACKS[name]
    s = f'<defs>{grad("f", p["top"], p["bottom"])}</defs><circle cx="96" cy="96" r="88" fill="url(#f)" stroke="{p["rim"]}" stroke-width="10"/>'
    s += f'<circle cx="86" cy="86" r="34" fill="none" stroke="{p["glyph"]}" stroke-width="14"/><path d="M112 112L140 140" stroke="{p["glyph"]}" stroke-width="18" stroke-linecap="round"/>'
    return s, 192, 192

def pad_images(name):
    out = {'pad.ARAH': dpad(name)}
    for key, label in (('A', 'A'), ('B', 'B'), ('TURBO_A', 'A»'), ('TURBO_B', 'B»')):
        out['pad.' + key] = round_button(name, label, False)
        out[f'pad.{key}.down'] = round_button(name, label, True)
    for key, w, h, size in (('L', 288, 144, 62), ('R', 288, 144, 62), ('SELECT', 276, 96, 40), ('START', 276, 96, 40)):
        for down in (False, True):
            out['pad.' + key + ('.down' if down else '')] = pill(name, w, h, down, lambda ink: text(w / 2, h / 2 + 1, key, size, ink))
    for key, kind, h in (('CEPAT', 'fast', 102), ('REWIND', 'rewind', 102), ('SIMPAN', 'save', 108), ('MUAT', 'load', 108), ('MENU', 'menu', 108)):
        out['pad.' + key] = command_button(name, key, kind, h)
    return out

def ui_images(name):
    return {'ui.home': scene(name), 'ui.menu': menu_back(name), 'ui.game': game_frame(name), 'ui.header': header(name),
            'ui.button': ui_button(name, False), 'ui.play': ui_button(name, True), 'ui.search': search_icon(name)}

def main():
    with sync_playwright() as p:
        browser = p.chromium.launch()
        page = browser.new_page()
        for name in PACKS:
            folder = os.path.join(ROOT, name)
            os.makedirs(folder, exist_ok=True)
            images = {**pad_images(name), **ui_images(name)}
            for slot, (inner, w, h) in images.items():
                page.set_viewport_size({'width': w, 'height': h})
                page.set_content(f'<style>body{{margin:0}}svg{{display:block}}</style><svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}">{inner}</svg>')
                png = page.screenshot(omit_background=True)
                image = Image.open(io.BytesIO(png)).convert('RGBA')
                if slot in ('ui.home', 'ui.menu', 'ui.game'):
                    image = image.convert('RGB').quantize(colors=224, dither=Image.Dither.FLOYDSTEINBERG)
                image.save(os.path.join(folder, slot + '.png'), optimize=True)
        browser.close()

if __name__ == '__main__':
    main()
