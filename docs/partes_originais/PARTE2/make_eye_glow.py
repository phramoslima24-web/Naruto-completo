#!/usr/bin/env python3
"""
Gera as mascaras de brilho (_glow.png) dos olhos do EyeLayer a partir das texturas existentes.
- NAO altera nenhuma textura original; so cria arquivos novos.
- Brilho = pixels vermelhos do iris (descartando o sangue, ligado a parte de baixo) + halo suave.
- Olhos cegos nao ganham brilho (ficam apagados de proposito).
Uso: python3 make_eye_glow.py <pasta textures/entity>
"""
import os, sys
from collections import deque
import numpy as np
from PIL import Image, ImageFilter

D = sys.argv[1]
BLOOD_ROW = 300      # linhas >= isto so contem sangue
SCLERA_MAX_ROW = 222 # o iris sempre fica acima da base da esclera (linha 219)

def red_mask(a):
    r, g, b, al = a[..., 0].astype(int), a[..., 1].astype(int), a[..., 2].astype(int), a[..., 3]
    return (r >= 110) & (r - g >= 55) & (r - b >= 55) & (al > 128)

def drop_blood(m):
    """Remove componentes (8-vizinhos) que tocam as linhas de sangue."""
    H, W = m.shape
    seen = np.zeros_like(m, dtype=bool)
    out = m.copy()
    ys, xs = np.where(m[BLOOD_ROW:, :])
    dq = deque()
    for y, x in zip(ys + BLOOD_ROW, xs):
        if not seen[y, x]:
            seen[y, x] = True; dq.append((y, x))
    while dq:
        y, x = dq.popleft()
        out[y, x] = False
        for dy in (-1, 0, 1):
            for dx in (-1, 0, 1):
                ny, nx = y + dy, x + dx
                if 0 <= ny < H and 0 <= nx < W and m[ny, nx] and not seen[ny, nx]:
                    seen[ny, nx] = True; dq.append((ny, nx))
    out[SCLERA_MAX_ROW:, :] = False
    return out

def make(src, dst):
    im = Image.open(src).convert("RGBA")
    a = np.array(im)
    m = drop_blood(red_mask(a))
    if m.sum() < 500:
        raise SystemExit(f"mascara muito pequena em {src}: {m.sum()}")
    core = np.zeros_like(a)
    core[m] = a[m]
    core[m, 3] = 255
    avg = a[m][:, :3].mean(axis=0)
    # halo: mascara borrada, cor media do iris, alfa reduzido
    mk = Image.fromarray((m * 255).astype("uint8"), "L")
    halo_a = np.array(mk.filter(ImageFilter.GaussianBlur(7))).astype(float) * 0.50
    halo = np.zeros_like(a)
    halo[..., 0] = min(255, avg[0] * 1.15); halo[..., 1] = avg[1] * 0.6; halo[..., 2] = avg[2] * 0.6
    halo[..., 3] = np.clip(halo_a, 0, 255).astype("uint8")
    # o halo nunca pinta fora dos olhos (so onde a textura original tem alfa)
    halo[..., 3] = np.where(a[..., 3] > 0, halo[..., 3], 0)
    out = halo.copy()
    sel = core[..., 3] > 0
    out[sel] = core[sel]
    Image.fromarray(out.astype("uint8"), "RGBA").save(dst, optimize=True)
    return int(m.sum())

made = []
for f in sorted(os.listdir(D)):
    if not f.endswith(".png") or f.endswith("_blind.png") or f.endswith("_glow.png"): continue
    if not (f.startswith("mangekyou_eyes_") or f.startswith("mangekyou_eternal_")): continue
    if f in ("mangekyou_eternal_rinne.png",): continue
    dst = f[:-4] + "_glow.png"
    n = make(os.path.join(D, f), os.path.join(D, dst))
    made.append((dst, n)); print(f"{dst:44s} pixels de nucleo: {n}")
print(len(made), "mascaras geradas")
