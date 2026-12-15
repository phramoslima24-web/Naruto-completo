"""Gera os sons (sintetizados) e icones originais da Parte 9. Requer numpy, Pillow e ffmpeg."""
import numpy as np, subprocess, wave, os, math, tempfile
from PIL import Image, ImageDraw
BASE = os.path.join(os.path.dirname(__file__), "..", "src/main/resources/assets/narutoto_ui")
SR = 44100
rng = np.random.default_rng(9)

def sweep(f0, f1, d, harm=(1, .4, .2)):
    t = np.linspace(0, d, int(SR * d), False)
    ph = 2 * np.pi * np.cumsum(np.linspace(f0, f1, len(t))) / SR
    return sum(a * np.sin(ph * (i + 1)) for i, a in enumerate(harm)), t

def noise(d, k):
    n = rng.uniform(-1, 1, int(SR * d))
    return np.convolve(n, np.ones(k) / k, "same")

def save(name, x):
    fade = int(SR * .015)
    x[:fade] *= np.linspace(0, 1, fade)
    x[-fade * 4:] *= np.linspace(1, 0, fade * 4)
    x = x / np.abs(x).max() * .7
    tmp = tempfile.mktemp(".wav")
    with wave.open(tmp, "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
        w.writeframes((x * 32767).astype("<i2").tobytes())
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", tmp, "-c:a", "libvorbis",
                    os.path.join(BASE, "sounds", name + ".ogg")], check=True)
    os.remove(tmp)

s, t = sweep(300, 1400, .7); save("dojutsu", s * np.exp(-t * 3) + noise(.7, 6) * np.exp(-t * 12))
s, t = sweep(55, 120, 1.6, (1, .7, .5, .3)); save("susanoo", (s + noise(1.6, 40) * 3) * np.minimum(t * 3, 1) * np.exp(-t))
s, t = sweep(900, 90, 1.0); save("kamui", s * (1 + .8 * np.sin(2 * np.pi * 14 * t)) * np.exp(-t * 2))
s, t = sweep(180, 180, 1.0, (1, .1, .6)); save("modo", (s + noise(1.0, 10)) * np.sin(np.pi * t))
s, t = sweep(110, 60, 1.8, (1, .5, .5)); save("edo", (s + noise(1.8, 90) * 4) * (.6 + .4 * np.sin(2 * np.pi * 5 * t)))
s, t = sweep(880, 880, .12); a = s * np.exp(-t * 20); s, t = sweep(1320, 1320, .3); save("notificacao", np.concatenate([a, s * np.exp(-t * 10)]))
s, t = sweep(660, 520, .09); save("clique", s * np.exp(-t * 35))

def icon(name, fn):
    im = Image.new("RGBA", (64, 64), (0, 0, 0, 0)); fn(ImageDraw.Draw(im))
    im.resize((16, 16), Image.LANCZOS).save(os.path.join(BASE, "textures/gui", name + ".png"))

def ring(d, r, fill, out=(20, 0, 0, 255), w=3):
    d.ellipse([32 - r, 32 - r, 32 + r, 32 + r], fill=fill, outline=out, width=w)

def dots(d, r, n, size):
    for i in range(n):
        a = 2 * math.pi * i / n - math.pi / 2
        x, y = 32 + r * math.cos(a), 32 + r * math.sin(a)
        d.ellipse([x - size, y - size, x + size, y + size], fill=(10, 0, 0, 255))

def sharingan(d):
    ring(d, 30, (200, 20, 20, 255)); ring(d, 17, None, w=2); ring(d, 6, (10, 0, 0, 255)); dots(d, 17, 3, 6)
def mangekyou(d):
    ring(d, 30, (200, 20, 20, 255))
    for i in range(3):
        d.pieslice([6, 6, 58, 58], i * 120 - 90, i * 120 - 42, fill=(10, 0, 0, 255))
    ring(d, 7, (10, 0, 0, 255))
def rinnegan(d):
    ring(d, 30, (168, 140, 220, 255))
    for r in (22, 14, 7): ring(d, r, None, (60, 30, 90, 255))
    ring(d, 3, (30, 0, 50, 255))
def byakugan(d):
    ring(d, 30, (232, 230, 245, 255), (120, 110, 160, 255)); ring(d, 12, (205, 200, 230, 255), (150, 140, 190, 255))
for f in (sharingan, mangekyou, rinnegan, byakugan): icon(f.__name__, f)
