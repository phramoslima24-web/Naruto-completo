#!/usr/bin/env python3
"""Gera as skins 64x64 (layout classico de jogador) dos NPCs de cla.
Uso: python3 tools/gen_skins.py   (requer Pillow)
Cada cla tem 5 skins: 0-2 ninjas (com protetor de testa) e 3-4 civis."""
from PIL import Image
import os

OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources",
                   "assets", "narutoto_clanexpansion", "textures", "entity")
os.makedirs(OUT, exist_ok=True)

def box(img, u, v, w, h, d, top=None, bottom=None, right=None, front=None, left=None, back=None):
    def paint(x, y, ww, hh, col):
        if col is None: return
        for i in range(ww):
            for j in range(hh):
                img.putpixel((x + i, y + j), col)
    paint(u + d, v, w, d, top)
    paint(u + d + w, v, w, d, bottom)
    paint(u, v + d, d, h, right)
    paint(u + d, v + d, w, h, front)
    paint(u + d + w, v + d, d, h, left)
    paint(u + d + w + d, v + d, w, h, back)

def solid(img, u, v, w, h, d, c):
    box(img, u, v, w, h, d, c, c, c, c, c, c)

def rgb(h, a=255):
    return ((h >> 16) & 255, (h >> 8) & 255, h & 255, a)

CLANS = {
    "uchiha":  dict(hair=0x15151c, shirt=[0x1f2a44, 0xe6e6ee, 0x2b2b3a], pants=0x1a2038, eye=0x2a2a2a, band=0x2c4a7c, emblem="fan"),
    "uzumaki": dict(hair=0xb5301f, shirt=[0xe67e22, 0x2f6e3a, 0xd35400], pants=0x2b2b2b, eye=0x3a5fb0, band=0x2c4a7c, emblem="spiral"),
    "hyuga":   dict(hair=0x3b2a20, shirt=[0xe8e4d0, 0xdad6c0, 0xc9c5b0], pants=0x7c8aa5, eye=0xe9e9f5, band=0x2c4a7c, emblem="none"),
    "nara":    dict(hair=0x2b1d14, shirt=[0x4a6b3a, 0x3d5c30, 0x55703f], pants=0x2e2a24, eye=0x2a2a2a, band=0x2c4a7c, emblem="none"),
}
SKIN = [0xf1c9a5, 0xe5b78f, 0xd9a577, 0xf5d3b3, 0xe0b088]

def make(clan, idx):
    c = CLANS[clan]
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    ninja = idx < 3
    skin = rgb(SKIN[idx])
    hair = rgb(c["hair"])
    shirt = rgb(c["shirt"][idx % 3] if ninja else c["shirt"][(idx + 1) % 3])
    pants = rgb(c["pants"])
    dark = tuple(int(v * 0.8) for v in shirt[:3]) + (255,)
    # cabeca
    box(img, 0, 0, 8, 8, 8, top=hair, bottom=skin, right=skin, front=skin, left=skin, back=hair)
    for x in range(8):       # franja e laterais de cabelo
        for y in range(2):
            img.putpixel((8 + x, 8 + y), hair)
    for y in range(8):
        for x in (0, 1, 2):
            if y < 3: img.putpixel((x, 8 + y), hair)
        for x in (16, 17, 18):
            if y < 3: img.putpixel((x, 8 + y), hair)
    if clan == "hyuga":      # cabelo comprido
        for y in range(8):
            for x in range(8): img.putpixel((24 + x, 8 + y), hair)
        for y in range(3, 8):
            img.putpixel((0, 8 + y), hair); img.putpixel((23, 8 + y), hair)
    if clan == "nara":       # rabo de cavalo
        for y in range(1, 5):
            for x in (27, 28): img.putpixel((24 + x - 24, 8 + y), hair)
    eye = rgb(c["eye"])
    img.putpixel((10, 12), eye); img.putpixel((13, 12), eye)
    img.putpixel((11, 12), (255, 255, 255, 255)); img.putpixel((14, 12), (255, 255, 255, 255))
    if clan == "hyuga":
        for p in ((10, 12), (11, 12), (13, 12), (14, 12)): img.putpixel(p, rgb(0xe9e9f5))
    if clan == "uzumaki" and idx == 0:   # marcas no rosto
        for y in (13, 14):
            img.putpixel((8, 8 + y - 8 + 5), (150, 90, 60, 255)); img.putpixel((15, 8 + y - 8 + 5), (150, 90, 60, 255))
    if ninja:                # protetor de testa
        band = rgb(c["band"])
        for x in range(8):
            img.putpixel((8 + x, 10), band)
        for x in range(0, 32):
            if x < 8 or 16 <= x < 24 or 24 <= x < 32: img.putpixel((x, 10), band)
        for x in (10, 11, 12, 13):
            img.putpixel((x, 10), (200, 205, 215, 255))
    # camada externa da cabeca (hat) vazia
    # corpo
    box(img, 16, 16, 8, 12, 4, top=shirt, bottom=pants, right=shirt, front=shirt, left=shirt, back=shirt)
    for x in range(8): img.putpixel((20 + x, 20), dark)  # gola
    if c["emblem"] == "fan":
        for x in range(34, 38):
            for y in range(22, 25): img.putpixel((x, y), (200, 40, 40, 255))
        for x in range(34, 38): img.putpixel((x, 25), (240, 240, 240, 255))
    if c["emblem"] == "spiral":
        for p in ((35, 23), (36, 23), (36, 24), (35, 24), (34, 23), (37, 24), (35, 22), (36, 25)):
            img.putpixel(p, (200, 40, 40, 255))
    if clan == "nara":       # colete tatico com bolsos
        vest = rgb(0x3d5c30)
        for y in range(21, 28):
            for x in (20, 21, 26, 27): img.putpixel((x, y), vest)
    # bracos (mangas + pele)
    arm_r = dict(top=shirt, bottom=skin, right=shirt, front=shirt, left=shirt, back=shirt)
    arm_l = dict(top=shirt, bottom=skin, right=shirt, front=shirt, left=shirt, back=shirt)
    box(img, 40, 16, 4, 12, 4, **arm_r)
    box(img, 32, 48, 4, 12, 4, **arm_l)
    for (ox, oy) in ((40, 16), (32, 48)):    # antebracos de pele / ataduras
        for x in range(16):
            for y in range(8, 12):
                px, py = ox + x, oy + 4 + y
                if px < 64 and py < 64:
                    col = skin if ninja is False else (235, 235, 225, 255)
                    if img.getpixel((px, py))[3] != 0 and x not in (0, 4, 8, 12): img.putpixel((px, py), col)
    # pernas
    leg = dict(top=pants, bottom=(40, 40, 50, 255), right=pants, front=pants, left=pants, back=pants)
    box(img, 0, 16, 4, 12, 4, **leg)
    box(img, 16, 48, 4, 12, 4, **leg)
    for (ox, oy) in ((0, 16), (16, 48)):     # sandalias/ataduras nos tornozelos
        for x in range(16):
            for y in (10, 11):
                px, py = ox + x, oy + 4 + y
                if img.getpixel((px, py))[3] != 0: img.putpixel((px, py), (30, 40, 70, 255) if ninja else (60, 45, 35, 255))
    return img

for clan in CLANS:
    for i in range(5):
        make(clan, i).save(os.path.join(OUT, f"clan_{clan}_{i}.png"))
print("skins geradas em", os.path.abspath(OUT))
