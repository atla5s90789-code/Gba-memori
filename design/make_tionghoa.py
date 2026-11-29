#!/usr/bin/env python3
"""Membuat paket skin 'tionghoa': tombol bunga plum, jendela kisi, koin, dan gadis berbusana hanfu.

Semua gambar disusun dari bentuk SVG buatan sendiri (karakter gadis juga orisinal) dan
dirender dengan CairoSVG, jadi tidak perlu browser. Tidak ada huruf Mandarin yang ditulis
sebagai teks, sehingga tidak bergantung pada font di mesin pembuat.

Jalankan: python3 design/make_tionghoa.py   (perlu cairosvg dan Pillow)
Hasilnya ke app/src/main/assets/skins/tionghoa/ (dibuat ulang oleh Gradle sebelum build).
"""
import io, math, os, random
import cairosvg
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'app', 'src', 'main', 'assets', 'skins', 'tionghoa')

RED_T, RED_B = '#C21A32', '#6B0A1B'
GOLD, GOLD_D = '#F2C14E', '#B8841F'
CREAM = '#FFF1CF'
HOT, HOT_INK = '#F2C14E', '#5A0A14'
JADE = '#3FA796'


def grad(i, a, b):
    return f'<linearGradient id="{i}" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="{a}"/><stop offset="1" stop-color="{b}"/></linearGradient>'


def text(x, y, s, size, color):
    # cairosvg tidak mengenal dominant-baseline, jadi dasar huruf dihitung sendiri
    return (f'<text x="{x}" y="{y + size * 0.36:.1f}" font-family="DejaVu Sans, sans-serif" font-weight="bold" '
            f'font-size="{size}" fill="{color}" text-anchor="middle">{s}</text>')


def blossom(cx, cy, r, fill, center, rot=0):
    """Bunga plum lima kelopak."""
    s = f'<g transform="translate({cx} {cy}) rotate({rot})">'
    for i in range(5):
        a = math.radians(72 * i - 90)
        s += f'<circle cx="{r * .62 * math.cos(a):.1f}" cy="{r * .62 * math.sin(a):.1f}" r="{r * .45:.1f}" fill="{fill}"/>'
    s += f'<circle r="{r * .22:.1f}" fill="{center}"/></g>'
    return s


def lantern(x, y, s=1.0, color='#D91E36'):
    return (f'<g transform="translate({x} {y}) scale({s})">'
            f'<path d="M0 -62V-44" stroke="{GOLD}" stroke-width="3"/>'
            f'<rect x="-14" y="-46" width="28" height="9" rx="3" fill="{GOLD}"/>'
            f'<ellipse cx="0" cy="0" rx="34" ry="40" fill="{color}"/>'
            f'<ellipse cx="0" cy="0" rx="18" ry="40" fill="none" stroke="#FFB4A0" stroke-width="2" opacity=".6"/>'
            f'<path d="M-34 0H34" stroke="#FFB4A0" stroke-width="2" opacity=".5"/>'
            f'<rect x="-14" y="36" width="28" height="9" rx="3" fill="{GOLD}"/>'
            f'<path d="M0 45V84M-6 45V74M6 45V74" stroke="{GOLD}" stroke-width="2.5"/></g>')


def cloud(x, y, s, color, opacity=1.0, flip=1):
    """Awan xiangyun sederhana: tiga busur bertumpuk dengan ekor melengkung."""
    return (f'<g transform="translate({x} {y}) scale({s * flip} {s})" opacity="{opacity}" fill="none" stroke="{color}" '
            f'stroke-width="5" stroke-linecap="round">'
            f'<path d="M-40 10 C-40 -12 -14 -18 -6 -2 C0 -20 30 -20 32 2 C46 -4 56 12 42 20 C30 28 -30 28 -40 10Z"/>'
            f'<path d="M-18 8 C-14 -2 -4 -2 0 8"/><path d="M42 20 C60 22 70 12 64 2"/></g>')


# ---------- tombol ----------

def round_button(label, down):
    fill = HOT if down else 'url(#f)'
    ink = HOT_INK if down else CREAM
    s = f'<defs>{grad("f", RED_T, RED_B)}</defs>'
    s += blossom(128, 128, 118, GOLD if not down else GOLD_D, GOLD_D, 0)
    s += blossom(128, 128, 108, fill, GOLD_D, 0)
    s += f'<circle cx="128" cy="128" r="66" fill="{fill}" stroke="{GOLD}" stroke-width="5"/>'
    s += f'<circle cx="128" cy="128" r="54" fill="none" stroke="{GOLD}" stroke-width="2" opacity=".6"/>'
    s += text(128, 128, label, 78 if len(label) == 1 else 62, ink)
    return s, 256, 256


def lattice(w, h, down, content):
    """Jendela kisi: persegi panjang dengan sudut dipotong dan bingkai ganda."""
    fill = HOT if down else 'url(#f)'
    ink = HOT_INK if down else CREAM
    c = h * 0.28
    def octa(m):
        return (f'{m + c},{m} {w - m - c},{m} {w - m},{m + c} {w - m},{h - m - c} '
                f'{w - m - c},{h - m} {m + c},{h - m} {m},{h - m - c} {m},{m + c}')
    s = f'<defs>{grad("f", RED_T, RED_B)}</defs>'
    s += f'<polygon points="{octa(4)}" fill="{fill}" stroke="{GOLD}" stroke-width="6" stroke-linejoin="round"/>'
    s += f'<polygon points="{octa(15)}" fill="none" stroke="{GOLD if not down else HOT_INK}" stroke-width="2" opacity=".55"/>'
    for x in (c * .55, w - c * .55):
        s += f'<rect x="{x - 5}" y="{h / 2 - 5}" width="10" height="10" fill="{GOLD if not down else HOT_INK}" transform="rotate(45 {x} {h / 2})"/>'
    return s + content(ink), w, h


def command_button(label, kind, h):
    def content(ink):
        y, r, x = h / 2, h * 0.2, 66
        def tri(a, b, c):
            return f'<polygon points="{a[0]},{a[1]} {b[0]},{b[1]} {c[0]},{c[1]}" fill="{ink}"/>'
        def box(x1, y1, x2, y2):
            return f'<rect x="{x1}" y="{y1}" width="{x2 - x1}" height="{y2 - y1}" fill="{ink}"/>'
        if kind == 'fast':
            icon = tri((x - r, y - r), (x, y), (x - r, y + r)) + tri((x, y - r), (x + r, y), (x, y + r))
        elif kind == 'rewind':
            icon = tri((x + r, y - r), (x, y), (x + r, y + r)) + tri((x, y - r), (x - r, y), (x, y + r))
        elif kind == 'save':
            icon = box(x - r, y + r * .65, x + r, y + r) + box(x - r * .22, y - r, x + r * .22, y - r * .1) + tri((x - r * .7, y - r * .15), (x + r * .7, y - r * .15), (x, y + r * .5))
        elif kind == 'load':
            icon = box(x - r, y + r * .65, x + r, y + r) + box(x - r * .22, y - r * .45, x + r * .22, y + r * .45) + tri((x - r * .7, y - r * .35), (x + r * .7, y - r * .35), (x, y - r))
        else:
            icon = ''.join(box(x - r, y + i * r * .7 - r * .16, x + r, y + i * r * .7 + r * .16) for i in (-1, 0, 1))
        return icon + text(176, y, label, 36 if len(label) <= 5 else 32, ink)
    return lattice(288, h, False, content)


def shoulder(label, down):
    """L dan R: pil dengan gulungan ruyi di kedua ujung."""
    w, h = 288, 144
    fill = HOT if down else 'url(#f)'
    ink = HOT_INK if down else CREAM
    curl = GOLD if not down else HOT_INK
    s = f'<defs>{grad("f", RED_T, RED_B)}</defs>'
    s += f'<rect x="5" y="5" width="{w - 10}" height="{h - 10}" rx="{h / 2 - 5}" fill="{fill}" stroke="{GOLD}" stroke-width="6"/>'
    for x, d in ((46, 1), (w - 46, -1)):
        s += (f'<path d="M{x} {h / 2 + 18} C{x - 22 * d} {h / 2 + 18} {x - 22 * d} {h / 2 - 20} {x} {h / 2 - 20} '
              f'C{x + 12 * d} {h / 2 - 20} {x + 12 * d} {h / 2 - 2} {x} {h / 2 - 2}" fill="none" stroke="{curl}" stroke-width="5" stroke-linecap="round"/>')
    s += text(w / 2, h / 2, label, 62, ink)
    return s, w, h


def dpad():
    cross = 'M134 8H250Q262 8 262 20V122H364Q376 122 376 134V250Q376 262 364 262H262V364Q262 376 250 376H134Q122 376 122 364V262H20Q8 262 8 250V134Q8 122 20 122H122V20Q122 8 134 8Z'
    s = f'<defs>{grad("f", RED_T, RED_B)}</defs>'
    s += f'<path d="{cross}" fill="url(#f)" stroke="{GOLD}" stroke-width="9" stroke-linejoin="round"/>'
    s += f'<path d="{cross}" fill="none" stroke="{GOLD}" stroke-width="2" opacity=".5" transform="translate(192 192) scale(.86) translate(-192 -192)"/>'
    for cx, cy, a in ((192, 58, 0), (326, 192, 90), (192, 326, 180), (58, 192, 270)):
        s += f'<polygon points="0,-30 29,20 -29,20" fill="{CREAM}" transform="translate({cx} {cy}) rotate({a})"/>'
    # koin kuno di tengah: cincin emas dengan lubang persegi
    s += f'<circle cx="192" cy="192" r="52" fill="{GOLD}"/><circle cx="192" cy="192" r="44" fill="{GOLD_D}" opacity=".35"/>'
    s += f'<rect x="170" y="170" width="44" height="44" fill="{RED_B}" stroke="{GOLD}" stroke-width="3"/>'
    return s, 384, 384


# ---------- gadis berbusana hanfu (karakter orisinal) ----------

def girl(x, y, s):
    """Gadis berdiri, titik (x, y) di tengah kaki. Tinggi sekitar 500 satuan sebelum diskalakan."""
    SKIN, HAIR, HAIR_L = '#FBE0C9', '#1E1426', '#3A2848'
    g = f'<g transform="translate({x} {y}) scale({s})">'
    # rambut belakang
    g += f'<path d="M-66 -318 C-92 -250 -90 -170 -72 -120 L72 -120 C90 -170 92 -250 66 -318Z" fill="{HAIR}"/>'
    # rok (hanfu ruqun): lebar, lipit, hiasan emas di tepi
    g += f'<defs>{grad("sk", "#E0324B", "#8E0F25")}{grad("top", "#F7E3B0", "#E3BE72")}</defs>'
    g += '<path d="M-62 -150 C-70 -60 -112 -10 -128 0 L128 0 C112 -10 70 -60 62 -150Z" fill="url(#sk)"/>'
    for dx in (-84, -52, -22, 8, 38, 68, 96):
        g += f'<path d="M{dx * .5:.0f} -140 L{dx * 1.18:.0f} -4" stroke="#FFFFFF" stroke-opacity=".12" stroke-width="3"/>'
    g += f'<path d="M-128 0 L128 0" stroke="{GOLD}" stroke-width="9"/><path d="M-120 -16 Q0 -2 120 -16" stroke="{GOLD}" stroke-width="3" fill="none" opacity=".8"/>'
    g += blossom(-78, -52, 22, '#FFD3DC', GOLD) + blossom(64, -78, 18, '#FFD3DC', GOLD) + blossom(20, -26, 15, '#FFD3DC', GOLD)
    # pita pinggang
    g += f'<rect x="-64" y="-176" width="128" height="30" rx="6" fill="{GOLD}"/><rect x="-64" y="-168" width="128" height="4" fill="{GOLD_D}"/>'
    g += f'<path d="M0 -161 C-28 -190 -50 -168 -40 -150 C-30 -134 -8 -150 0 -161Z" fill="#D91E36"/><path d="M0 -161 C28 -190 50 -168 40 -150 C30 -134 8 -150 0 -161Z" fill="#D91E36"/>'
    g += f'<path d="M-6 -150 Q-14 -112 -22 -96 M6 -150 Q16 -112 24 -92" stroke="#D91E36" stroke-width="7" fill="none" stroke-linecap="round"/>'
    # baju atas: kerah silang (jiaoling) dan badan
    g += f'<path d="M-62 -280 L-48 -150 L48 -150 L62 -280 Q0 -262 -62 -280Z" fill="url(#top)"/>'
    g += f'<path d="M-30 -290 L22 -180 L-4 -176 L-48 -270Z" fill="#FFFFFF" opacity=".25"/>'
    g += f'<path d="M-36 -296 L24 -170" stroke="{GOLD_D}" stroke-width="6" fill="none"/><path d="M36 -296 L-24 -170" stroke="#D91E36" stroke-width="7" fill="none"/>'
    # leher
    g += f'<rect x="-14" y="-318" width="28" height="30" fill="{SKIN}"/>'
    # lengan lebar
    g += f'<path d="M-56 -278 C-110 -270 -150 -230 -176 -150 C-150 -128 -112 -134 -96 -168 L-60 -226Z" fill="#F7E3B0"/>'
    g += f'<path d="M-176 -150 C-150 -128 -112 -134 -96 -168" stroke="{GOLD}" stroke-width="8" fill="none"/>'
    g += f'<path d="M56 -278 C110 -270 150 -232 170 -168 C150 -150 116 -154 96 -176 L60 -226Z" fill="#F7E3B0"/>'
    g += f'<path d="M170 -168 C150 -150 116 -154 96 -176" stroke="{GOLD}" stroke-width="8" fill="none"/>'
    # tangan dan kipas bulat di kanan
    g += f'<circle cx="-136" cy="-132" r="14" fill="{SKIN}"/><circle cx="160" cy="-168" r="14" fill="{SKIN}"/>'
    g += (f'<g transform="translate(176 -228) rotate(14)"><path d="M0 60V92" stroke="#7A4A22" stroke-width="7" stroke-linecap="round"/>'
          f'<circle r="58" fill="#FFE9EE" stroke="{GOLD}" stroke-width="6"/>' + blossom(0, 0, 70, '#F27A96', GOLD) +
          f'<circle r="44" fill="none" stroke="{GOLD}" stroke-width="2" opacity=".6"/></g>')
    # kepala
    g += f'<ellipse cx="0" cy="-376" rx="50" ry="56" fill="{SKIN}"/>'
    # poni dan rambut atas
    g += f'<path d="M-58 -372 C-64 -440 -30 -450 0 -450 C34 -450 66 -438 58 -372 C48 -398 38 -410 14 -412 C-8 -396 -34 -398 -58 -372Z" fill="{HAIR}"/>'
    g += f'<path d="M-4 -446 C-20 -420 -34 -410 -52 -392" stroke="{HAIR_L}" stroke-width="3" fill="none" opacity=".7"/>'
    # sanggul ganda dengan pita dan jepit bunga
    for sx in (-1, 1):
        g += f'<circle cx="{sx * 46}" cy="-436" r="26" fill="{HAIR}"/><path d="M{sx * 30} -444 Q{sx * 46} -454 {sx * 62} -440" stroke="{HAIR_L}" stroke-width="3" fill="none"/>'
        g += f'<path d="M{sx * 40} -420 Q{sx * 40} -400 {sx * 52} -386" stroke="#D91E36" stroke-width="5" fill="none" stroke-linecap="round"/>'
        g += f'<rect x="{sx * 46 - 5}" y="-418" width="10" height="10" fill="#D91E36" transform="rotate(45 {sx * 46} -413)"/>'
    g += f'<path d="M-6 -462 L70 -392" stroke="{GOLD}" stroke-width="3"/>' + blossom(70, -392, 30, '#F27A96', GOLD) + f'<circle cx="-6" cy="-463" r="5" fill="{GOLD}"/>'
    g += f'<path d="M62 -392 L66 -350" stroke="{GOLD}" stroke-width="2"/><circle cx="66" cy="-346" r="5" fill="{JADE}"/>'
    # wajah: mata, alis, pipi, mulut
    for sx in (-1, 1):
        g += f'<ellipse cx="{sx * 20}" cy="-366" rx="8" ry="11" fill="#2A1630"/><circle cx="{sx * 20 + 2}" cy="-370" r="3.2" fill="#FFFFFF"/><circle cx="{sx * 20 - 2}" cy="-361" r="1.6" fill="#FFFFFF"/>'
        g += f'<path d="M{sx * 20 - 11} -388 Q{sx * 20} -396 {sx * 20 + 11} -388" stroke="{HAIR}" stroke-width="3" fill="none" stroke-linecap="round"/>'
        g += f'<ellipse cx="{sx * 31}" cy="-346" rx="11" ry="6" fill="#F59BA5" opacity=".6"/>'
    g += '<path d="M-7 -336 Q0 -329 7 -336" stroke="#D13F5A" stroke-width="3.5" fill="none" stroke-linecap="round"/>'
    g += '<circle cx="0" cy="-354" r="1.8" fill="#E8B79A"/>'
    # tali pita rambut yang jatuh ke bahu
    g += f'<path d="M-52 -380 C-62 -330 -64 -290 -60 -246" stroke="{HAIR}" stroke-width="16" fill="none" stroke-linecap="round"/>'
    g += f'<path d="M52 -380 C62 -330 64 -290 60 -246" stroke="{HAIR}" stroke-width="16" fill="none" stroke-linecap="round"/>'
    g += '<circle cx="-60" cy="-246" r="8" fill="#D91E36"/><circle cx="60" cy="-246" r="8" fill="#D91E36"/>'
    return g + '</g>'


# ---------- latar ----------

def scene(with_girl=True, girl_x=1010, girl_scale=0.94):
    """Latar 1280x576: malam bulan purnama, gunung berkabut, pagoda, lampion, kelopak plum."""
    w, h = 1280, 576
    rng = random.Random(88)
    s = f'<defs>{grad("sky", "#2A0714", "#A5233A")}<radialGradient id="m"><stop offset="0" stop-color="#FFE9B0" stop-opacity=".55"/><stop offset="1" stop-color="#FFE9B0" stop-opacity="0"/></radialGradient></defs>'
    s += f'<rect width="{w}" height="{h}" fill="url(#sky)"/>'
    s += ''.join(f'<circle cx="{rng.uniform(0, w):.0f}" cy="{rng.uniform(0, 230):.0f}" r="{rng.uniform(.7, 1.9):.1f}" fill="#FFE9C8" opacity="{rng.uniform(.35, .85):.2f}"/>' for _ in range(60))
    s += '<circle cx="330" cy="190" r="190" fill="url(#m)"/><circle cx="330" cy="190" r="96" fill="#FFE7A8"/>'
    s += '<circle cx="306" cy="172" r="14" fill="#F3CF82" opacity=".6"/><circle cx="356" cy="214" r="9" fill="#F3CF82" opacity=".5"/>'
    s += cloud(560, 120, 1.6, GOLD, .55) + cloud(150, 80, 1.1, GOLD, .4) + cloud(1120, 70, 1.3, GOLD, .45, -1)
    # gunung karst berlapis
    s += '<path d="M0 410 L80 300 L130 350 L210 250 L290 380 L360 320 L460 410 V576 H0Z" fill="#7E2036" opacity=".7"/>'
    s += '<path d="M380 420 L470 290 L520 340 L610 230 L700 360 L760 300 L860 420 V576 H380Z" fill="#611429" opacity=".85"/>'
    s += '<path d="M0 470 Q300 400 640 470 T1280 450 V576 H0Z" fill="#3E0B1D"/>'
    # pagoda tiga tingkat di kiri
    px, pb = 205, 478
    pag = '#2A0814'
    s += f'<rect x="{px - 34}" y="{pb - 40}" width="68" height="40" fill="{pag}"/>'
    for i, wd in enumerate((100, 80, 60)):
        y = pb - 40 - i * 50
        s += f'<path d="M{px - wd} {y - 8} Q{px} {y - 34} {px + wd} {y - 8} L{px + wd - 10} {y} L{px - wd + 10} {y}Z" fill="{pag}"/>'
        s += f'<rect x="{px - wd * .55}" y="{y - 50}" width="{wd * 1.1}" height="42" fill="{pag}"/>'
        s += f'<rect x="{px - 8}" y="{y - 40}" width="16" height="22" fill="#F2A93B" opacity=".75"/>'
    s += f'<path d="M{px} {pb - 190} V{pb - 226}" stroke="{pag}" stroke-width="5"/><circle cx="{px}" cy="{pb - 230}" r="6" fill="{pag}"/>'
    # air dengan pantulan bulan
    s += '<path d="M0 500 Q320 470 640 505 T1280 490 V576 H0Z" fill="#2A0814"/>'
    for i in range(7):
        s += f'<path d="M{250 + i * 14} {512 + i * 8} H{410 - i * 14}" stroke="#FFE7A8" stroke-width="3" opacity="{.5 - i * .05:.2f}" stroke-linecap="round"/>'
    # lampion bergantung
    for lx, ly, sc in ((620, 0, .9), (700, 40, .72), (800, -20, 1.0), (1180, 20, .8), (90, 30, .7)):
        s += lantern(lx, ly + 62 * sc, sc)
    # kelopak plum yang jatuh
    for _ in range(22):
        s += blossom(rng.uniform(0, w), rng.uniform(30, 520), rng.uniform(14, 28), '#FFC9D4', '#F27A96', rng.uniform(0, 72)).replace('<g ', '<g opacity=".8" ', 1)
    # ranting plum di sudut kanan atas
    s += f'<path d="M1280 20 C1200 40 1150 90 1080 100 M1180 52 C1170 90 1140 120 1120 150" stroke="#3A1018" stroke-width="7" fill="none" stroke-linecap="round"/>'
    for bx, by, br in ((1090, 98, 26), (1170, 60, 22), (1124, 148, 20), (1235, 30, 18), (1060, 118, 16)):
        s += blossom(bx, by, br, '#FFC9D4', '#F2C14E')
    if with_girl:
        s += girl(girl_x, 556, girl_scale)
    return s, w, h


def game_frame():
    inner, w, h = scene(with_girl=False)
    s = inner + '<rect width="1280" height="576" fill="#000000" opacity=".45"/>'
    s += girl(1176, 566, .5) + girl(104, 566, .5).replace('<g transform="translate(104 566) scale(0.5)"', '<g transform="translate(104 566) scale(-0.5 0.5)"', 1)
    s += f'<rect x="206" y="-8" width="868" height="592" fill="#000000" stroke="{GOLD}" stroke-width="5"/>'
    s += f'<rect x="196" y="-8" width="888" height="592" fill="none" stroke="#C21A32" stroke-width="3"/>'
    return s, w, h


def menu_back():
    inner, w, h = scene()
    return inner + '<rect width="1280" height="576" fill="#000000" opacity=".58"/>', w, h


def header():
    s = f'<defs>{grad("f", RED_T, RED_B)}</defs><rect width="1280" height="120" fill="url(#f)"/>'
    for i in range(0, 1300, 128):
        s += cloud(i + 64, 60, .9, GOLD, .45)
    for x in range(40, 1280, 128):
        s += blossom(x, 22, 14, '#FFC9D4', GOLD)
    s += f'<rect y="108" width="1280" height="12" fill="{GOLD}"/>'
    s += ''.join(f'<rect x="{x}" y="111" width="22" height="6" fill="#C21A32"/>' for x in range(8, 1280, 44))
    return s, 1280, 120


def ui_button(primary):
    """Dipotong sembilan bagian di aplikasi, jadi hiasan hanya di tepi."""
    top, bottom = ('#EBAE3C', '#B06A14') if primary else (RED_T, RED_B)
    rim = '#5A0A14' if primary else GOLD
    s = f'<defs>{grad("f", top, bottom)}</defs>'
    s += f'<rect x="3" y="3" width="378" height="122" rx="26" fill="url(#f)" stroke="{rim}" stroke-width="6"/>'
    s += f'<rect x="14" y="13" width="356" height="102" rx="17" fill="none" stroke="#FFFFFF" stroke-width="2" opacity=".28"/>'
    for x, y in ((26, 26), (358, 26), (26, 102), (358, 102)):
        s += f'<rect x="{x - 4}" y="{y - 4}" width="8" height="8" fill="{rim}" transform="rotate(45 {x} {y})" opacity=".85"/>'
    return s, 384, 128


def search_icon():
    s = f'<defs>{grad("f", RED_T, RED_B)}</defs><circle cx="96" cy="96" r="88" fill="url(#f)" stroke="{GOLD}" stroke-width="10"/>'
    s += f'<circle cx="86" cy="86" r="34" fill="none" stroke="{CREAM}" stroke-width="14"/><path d="M112 112L140 140" stroke="{CREAM}" stroke-width="18" stroke-linecap="round"/>'
    return s, 192, 192


def pad_images():
    out = {'pad.ARAH': dpad()}
    for key, label in (('A', 'A'), ('B', 'B'), ('TURBO_A', 'A»'), ('TURBO_B', 'B»')):
        out['pad.' + key] = round_button(label, False)
        out[f'pad.{key}.down'] = round_button(label, True)
    for key in ('L', 'R'):
        out['pad.' + key] = shoulder(key, False)
        out[f'pad.{key}.down'] = shoulder(key, True)
    for key in ('SELECT', 'START'):
        for down in (False, True):
            out['pad.' + key + ('.down' if down else '')] = lattice(276, 96, down, lambda ink, k=key: text(138, 48, k, 40, ink))
    for key, kind, h in (('CEPAT', 'fast', 102), ('REWIND', 'rewind', 102), ('SIMPAN', 'save', 108), ('MUAT', 'load', 108), ('MENU', 'menu', 108)):
        out['pad.' + key] = command_button(key, kind, h)
    return out


def ui_images():
    return {'ui.home': scene(), 'ui.menu': menu_back(), 'ui.game': game_frame(), 'ui.header': header(),
            'ui.button': ui_button(False), 'ui.play': ui_button(True), 'ui.search': search_icon()}


def main():
    os.makedirs(OUT, exist_ok=True)
    for slot, (inner, w, h) in {**pad_images(), **ui_images()}.items():
        svg = f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}">{inner}</svg>'
        png = cairosvg.svg2png(bytestring=svg.encode('utf-8'))
        image = Image.open(io.BytesIO(png)).convert('RGBA')
        if slot in ('ui.home', 'ui.menu', 'ui.game'):
            image = image.convert('RGB').quantize(colors=224, dither=Image.Dither.FLOYDSTEINBERG)
        image.save(os.path.join(OUT, slot + '.png'), optimize=True)
    print('selesai:', len(os.listdir(OUT)), 'gambar di', os.path.normpath(OUT))


if __name__ == '__main__':
    main()
