#!/usr/bin/env python3
"""
Validador estatico do addon Narutoto - Mangekyou (Parte 2/9).

NAO substitui compilar e testar no jogo. Verifica, sem Minecraft/Forge/Gradle:
  1. JSON valido em todos os recursos.
  2. Paridade pt_br x en_us.
  3. Chaves de traducao usadas pelo codigo (msg./tooltip./gui./key./jutsu./implant./item./block.) existem.
  4. Texturas dos olhos (todas as combinacoes que o EyeLayer pode montar) e texturas de itens existem.
  5. Registros duplicados (itens, blocos, entidades), ids duplicados de Ability/Implant, nomes de jutsu unicos.
  6. Pacotes de rede: ids sequenciais, classes unicas, todos os *Packet.java registrados.
  7. Classes com @SubscribeEvent estatico registradas no barramento (ou nao).
  8. Referencias a texturas/modelos dentro dos JSON de modelo/blockstate.
  9. Mod id coerente entre mods.toml, MangekyouAddon e pastas de assets.

Uso: python3 validate_part2.py <raiz-do-projeto-do-addon>
Saida: codigo 0 se nao houver ERRO (avisos nao reprovam).
"""
import json
import os
import re
import sys
from collections import Counter

ROOT = sys.argv[1] if len(sys.argv) > 1 else "."
JAVA = os.path.join(ROOT, "src/main/java/com/narutotoaddon/mangekyou")
RES = os.path.join(ROOT, "src/main/resources")
MODID = "narutoto_mangekyou"
ASSETS = os.path.join(RES, "assets", MODID)

errors, warns, oks = [], [], []


def err(m): errors.append(m)
def warn(m): warns.append(m)
def ok(m): oks.append(m)


def read(p):
    with open(p, encoding="utf-8") as f:
        return f.read()


def java_files():
    return sorted(f for f in os.listdir(JAVA) if f.endswith(".java"))


SRC = {f: read(os.path.join(JAVA, f)) for f in java_files()}
ALL = "\n".join(SRC.values())

# ---------------------------------------------------------------- 1. JSON
bad = 0
n_json = 0
for d, _, fs in os.walk(RES):
    for f in fs:
        if f.endswith(".json") or f.endswith(".mcmeta"):
            n_json += 1
            try:
                json.loads(read(os.path.join(d, f)))
            except Exception as e:
                bad += 1
                err(f"JSON invalido: {os.path.relpath(os.path.join(d, f), ROOT)}: {e}")
if not bad:
    ok(f"{n_json} arquivos JSON/mcmeta validos")

# ---------------------------------------------------------------- 2. lang
lang = {}
for l in ("pt_br", "en_us"):
    p = os.path.join(ASSETS, "lang", l + ".json")
    if os.path.exists(p):
        lang[l] = json.loads(read(p))
    else:
        err(f"lang ausente: {l}")
if len(lang) == 2:
    a, b = set(lang["pt_br"]), set(lang["en_us"])
    for k in sorted(a - b): err(f"chave so no pt_br: {k}")
    for k in sorted(b - a): err(f"chave so no en_us: {k}")
    if a == b:
        ok(f"lang: pt_br e en_us com as mesmas {len(a)} chaves")
    for l, d in lang.items():
        for k, v in d.items():
            if not isinstance(v, str) or not v.strip():
                err(f"lang {l}: valor vazio em {k}")

# ---------------------------------------------------------------- enums
def enum_body(name, text):
    m = re.search(r"enum\s+" + name + r"\s*\{(.*?)\n\s*;?\s*(?:/\*\*|public static final|public final|private)", text, re.S)
    return m.group(1) if m else ""


ab_ids = re.findall(r'^\s*([A-Z_]+)\("([a-z_0-9]+)"\s*,\s*\d+\s*,\s*\d+\s*,\s*Eye\.\w+\)', SRC["Ability.java"], re.M)
imp_ids = re.findall(r'^\s*([A-Z_]+)\("([a-z_0-9]+)"', SRC["Implant.java"], re.M)
imp_ids = [(c, i) for c, i in imp_ids if c in ("ITACHI", "SHISUI", "MADARA", "SASUKE", "RINNE", "OBITO")]
for kind, lst in (("Ability", ab_ids), ("Implant", imp_ids)):
    ids = [i for _, i in lst]
    dup = [k for k, v in Counter(ids).items() if v > 1]
    if dup:
        err(f"{kind}: ids duplicados {dup}")
    else:
        ok(f"{kind}: {len(ids)} ids unicos")
    consts = [c for c, _ in lst]
    dupc = [k for k, v in Counter(consts).items() if v > 1]
    if dupc:
        err(f"{kind}: constantes duplicadas {dupc}")

# ---------------------------------------------------------------- 3. chaves de traducao
def has_key(k):
    return all(k in d for d in lang.values()) if lang else False


missing = set()
for _, i in ab_ids:
    k = f"jutsu.mkaddon.{i}"
    if not has_key(k): missing.add(k)
for _, i in imp_ids:
    k = f"implant.{MODID}.{i}"
    if not has_key(k): missing.add(k)

items = re.findall(r'ITEMS\.register\("([a-z_0-9]+)"', SRC["ModItems.java"])
for i in items:
    k = f"item.{MODID}.{i}"
    if not has_key(k): missing.add(k)
for b in re.findall(r'BLOCKS\.register\("([a-z_0-9]+)"', SRC["ModBlocks.java"]):
    k = f"block.{MODID}.{b}"
    if not has_key(k): missing.add(k)
for e in re.findall(r'ENTITIES\.register\("([a-z_0-9]+)"', SRC["ModEntities.java"]) + \
        re.findall(r'susanoo\("([a-z_0-9]+)"\)', SRC["ModEntities.java"]):
    k = f"entity.{MODID}.{e}"
    if not has_key(k):
        warn(f"sem nome de entidade (opcional): {k}")

# literais completos
for k in re.findall(r'translatable\("([a-z0-9_.]+)"', ALL):
    if not has_key(k): missing.add(k)
# "prefixo." + MangekyouAddon.MODID + ".sufixo"
for pre, suf in re.findall(r'"([a-z]+)\."\s*\+\s*MangekyouAddon\.MODID\s*\+\s*"\.([a-z0-9_]+)"', ALL):
    k = f"{pre}.{MODID}.{suf}"
    if not has_key(k): missing.add(k)
# helpers msg(p, "chave") e msg(p, cond ? "a" : "b")
for call in re.findall(r'\bmsg\(\s*\w+\s*,\s*([^;]*?)\)\s*;', ALL):
    for s in re.findall(r'"([a-z0-9_]+)"', call):
        k = f"msg.{MODID}.{s}"
        if not has_key(k): missing.add(k)
# chaves de teclas e categorias
for k in (f"key.{MODID}.use", f"key.{MODID}.cycle", f"key.categories.{MODID}"):
    if not has_key(k): missing.add(k)
# Itens que pertencem a OUTRAS partes (Kamui/Obito) ou a codigo morto: viram aviso, nao erro
OTHER_PART = re.compile(r"^(jutsu\.mkaddon\.(kamui_|mode_|truth_seeking)|msg\.%s\.(mode_|balls_))" % MODID)
DEAD = {f"msg.{MODID}.eye_cost"}  # so usada por EyeCost.java (nao referenciada)
missing = {k for k in missing if k not in ("msg.", "tooltip.")}
for k in sorted(missing):
    if OTHER_PART.match(k):
        warn(f"[outra parte: Kamui/Obito] chave ausente: {k}")
    elif k in DEAD:
        warn(f"[codigo morto] chave ausente: {k}")
    else:
        err(f"chave de traducao ausente: {k}")
missing = {k for k in missing if not OTHER_PART.match(k) and k not in DEAD}
if not missing:
    ok("todas as chaves de traducao usadas existem nos dois idiomas")

# nomes de jutsu: o Narutoto grava o NOME TRADUZIDO -> precisam ser unicos por idioma
for l, d in lang.items():
    names = {i: d.get(f"jutsu.mkaddon.{i}") for _, i in ab_ids}
    cnt = Counter(v for v in names.values() if v)
    for v, c in cnt.items():
        if c > 1:
            err(f"lang {l}: nome de jutsu repetido ({c}x): {v!r}")
    if not any(c > 1 for c in cnt.values()):
        ok(f"lang {l}: {len(names)} nomes de jutsu unicos")

# ---------------------------------------------------------------- 4. texturas
def tex(path):
    return os.path.exists(os.path.join(ASSETS, "textures", path))


can_blind = {"itachi", "shisui", "madara"}
for _, i in imp_ids:
    for base in ("mangekyou_eyes_", "mangekyou_eternal_"):
        if base == "mangekyou_eternal_" and i == "rinne":
            continue  # o Rinne nao tem versao eterna (EyeLayer retorna antes)
        p = f"entity/{base}{i}.png"
        if not tex(p): err(f"textura de olho ausente: {p}")
        if i in can_blind:
            p = f"entity/{base}{i}_blind.png"
            if not tex(p): err(f"textura de olho cego ausente: {p}")
if not any("textura de olho" in e for e in errors):
    ok("todas as texturas que o EyeLayer pode montar existem")

# brilho (se o projeto ja usar glow)
if "_glow" in SRC.get("EyeLayer.java", ""):
    miss = []
    for _, i in imp_ids:
        for base in ("mangekyou_eyes_", "mangekyou_eternal_"):
            if base == "mangekyou_eternal_" and i == "rinne":
                continue
            if not tex(f"entity/{base}{i}_glow.png"): miss.append(f"{base}{i}_glow.png")
    for m in miss: err(f"mascara de brilho ausente: {m}")
    if not miss: ok("mascaras de brilho (_glow) existem para todos os olhos")

# modelos de item -> texturas
for _, i in imp_ids:
    mp = os.path.join(ASSETS, "models/item", ("rinne_sharingan" if i == "rinne" else f"mangekyou_{i}") + ".json")
    if not os.path.exists(mp):
        err(f"modelo de item ausente: {os.path.relpath(mp, ROOT)}")
        continue
    m = json.loads(read(mp))
    for layer, t in (m.get("textures") or {}).items():
        ns, _, path = t.partition(":")
        if ns == MODID and not tex(path + ".png"):
            err(f"{os.path.basename(mp)}: textura inexistente {t}")
for it in items:
    if not os.path.exists(os.path.join(ASSETS, "models/item", it + ".json")):
        err(f"item registrado sem modelo: {it}")
if not any("modelo de item" in e or "item registrado sem" in e for e in errors):
    ok("modelos de item presentes e com texturas existentes")

# blockstates -> modelos -> texturas
for d, _, fs in os.walk(os.path.join(ASSETS, "blockstates")):
    for f in fs:
        bs = json.loads(read(os.path.join(d, f)))
        for v in (bs.get("variants") or {}).values():
            for opt in (v if isinstance(v, list) else [v]):
                mdl = opt["model"]
                ns, _, path = mdl.partition(":")
                if ns == MODID:
                    mp = os.path.join(ASSETS, "models", path + ".json")
                    if not os.path.exists(mp):
                        err(f"blockstate {f}: modelo inexistente {mdl}")
                        continue
                    mj = json.loads(read(mp))
                    for t in (mj.get("textures") or {}).values():
                        n2, _, p2 = t.partition(":")
                        if n2 == MODID and not tex(p2 + ".png"):
                            err(f"modelo {mdl}: textura inexistente {t}")
ok("blockstates/modelos de bloco verificados")

# ---------------------------------------------------------------- 5. registros duplicados
for fname, pat in (("ModItems.java", r'ITEMS\.register\("([a-z_0-9]+)"'),
                   ("ModBlocks.java", r'BLOCKS\.register\("([a-z_0-9]+)"'),
                   ("ModEntities.java", r'ENTITIES\.register\("([a-z_0-9]+)"')):
    names = re.findall(pat, SRC[fname])
    if fname == "ModEntities.java":
        names += re.findall(r'=\s*susanoo\("([a-z_0-9]+)"\)', SRC[fname])
    dup = [k for k, v in Counter(names).items() if v > 1]
    if dup: err(f"{fname}: registros duplicados {dup}")
    else: ok(f"{fname}: {len(names)} registros unicos")

# ---------------------------------------------------------------- 6. rede
net = SRC["Net.java"]
msgs = re.findall(r"registerMessage\(\s*([^,]+),\s*(\w+)\.class", net)
classes = [c for _, c in msgs]
dup = [k for k, v in Counter(classes).items() if v > 1]
if dup: err(f"Net: pacote registrado mais de uma vez: {dup}")
packet_files = [f[:-5] for f in SRC if f.endswith("Packet.java")]
unreg = [p for p in packet_files if p not in classes]
for p in unreg: err(f"pacote nunca registrado no Net: {p}")
if not unreg and not dup:
    ok(f"Net: {len(classes)} pacotes registrados, nenhum faltando ou duplicado")
if not re.search(r"id\+\+", net) and len(msgs) > 1:
    warn("Net: ids dos pacotes nao usam id++")

# ---------------------------------------------------------------- 7. handlers
reg = set(re.findall(r"EVENT_BUS\.register\((\w+)\.class\)", ALL))
for f, t in SRC.items():
    cls = f[:-5]
    if re.search(r"@SubscribeEvent[\s\S]{0,200}?public static", t) and cls not in reg:
        if cls in ("ClientEvents",):
            continue
        if cls in ("NativeKamui", "ObitoHandler"):
            warn(f"[outra parte: Kamui/Obito] {cls} tem @SubscribeEvent mas NAO esta registrada (nao tocada na Parte 2)")
            continue
        if cls == "EyeDrops":
            warn("[codigo morto] EyeDrops nao registrada (drops removidos na 2.9.0)")
            continue
        warn(f"classe com @SubscribeEvent estatico nao registrada no barramento: {cls}")
ok(f"handlers registrados no barramento: {len(reg)}")

# ---------------------------------------------------------------- 9. modid
toml = read(os.path.join(RES, "META-INF/mods.toml"))
m = re.search(r'modId="([^"]+)"', toml)
if not m or m.group(1) != MODID:
    err("modId do mods.toml difere de narutoto_mangekyou")
if f'MODID = "{MODID}"' not in SRC["MangekyouAddon.java"]:
    err("MODID em MangekyouAddon.java difere do esperado")
else:
    ok("modId coerente (mods.toml, MangekyouAddon, assets)")

# ---------------------------------------------------------------- relatorio
print("=== OK ===")
for o in oks: print("  [ok] " + o)
print("=== AVISOS ===")
for w in warns: print("  [aviso] " + w)
print("=== ERROS ===")
for e in errors: print("  [ERRO] " + e)
print(f"\nResumo: {len(oks)} ok, {len(warns)} avisos, {len(errors)} erros")
sys.exit(1 if errors else 0)
