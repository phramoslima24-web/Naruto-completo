#!/usr/bin/env python3
"""Verificacoes estaticas offline do addon NarutoTo_ClanExpansion.

Uso: python3 tools/verify_project.py caminho/para/narutoto-0_4_1-forge.jar
Confere (1) todos os campos/metodos do NarutoTo usados por reflexao no bytecode do JAR, (2) IDs de conquistas, estrutura
e entidades do NarutoTo referenciados, (3) chaves de traducao usadas no codigo, (4) JSONs/advancements, (5) skins.
Sai com codigo != 0 se algo falhar. Nao substitui a compilacao (GitHub Actions) nem testes dentro do jogo.
"""
import glob, json, os, re, struct, sys, zipfile

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
JAVA = os.path.join(ROOT, "src/main/java")
RES = os.path.join(ROOT, "src/main/resources")
M = "narutoto_clanexpansion"
fails, oks = [], 0

def check(cond, msg):
    global oks
    if cond: oks += 1
    else: fails.append(msg); print("FALHA:", msg)

def classinfo(data):
    p = 8; n = struct.unpack('>H', data[p:p+2])[0]; p += 2
    cp = [None]*n; i = 1
    while i < n:
        t = data[p]; p += 1
        if t == 1:
            l = struct.unpack('>H', data[p:p+2])[0]; cp[i] = data[p+2:p+2+l].decode('utf8', 'replace'); p += 2+l
        elif t in (3, 4): p += 4
        elif t in (5, 6): p += 8; i += 1
        elif t in (7, 8, 16, 19, 20): p += 2
        elif t in (9, 10, 11, 12, 17, 18): p += 4
        elif t == 15: p += 3
        i += 1
    p += 6
    ni = struct.unpack('>H', data[p:p+2])[0]; p += 2 + 2*ni
    def members():
        nonlocal p
        out = []; c = struct.unpack('>H', data[p:p+2])[0]; p += 2
        for _ in range(c):
            a, nm, ds, ac = struct.unpack('>HHHH', data[p:p+8]); p += 8
            for _ in range(ac):
                _, al = struct.unpack('>HI', data[p:p+6]); p += 6 + al
            out.append((a, cp[nm], cp[ds]))
        return out
    return {"fields": members(), "methods": members(), "strings": set(x for x in cp if isinstance(x, str))}

def main(jar_path):
    jar = zipfile.ZipFile(jar_path)
    names = set(jar.namelist())

    # 1) reflexao do NarutoBridge
    pv = classinfo(jar.read("net/mcreator/narutoto/network/NarutotoModVariables$PlayerVariables.class"))
    mv = classinfo(jar.read("net/mcreator/narutoto/network/NarutotoModVariables.class"))
    fields = {n: (a, d) for a, n, d in pv["fields"]}
    for name, desc in [("if_show_uchiha", "Z"), ("if_show_uzumaki", "Z"), ("if_show_hyuga", "Z"), ("if_show_nara", "Z"),
                       ("have_clan", "Z"), ("show_rank", "D"), ("ninja_level", "D"), ("money", "D"),
                       ("chakra", "D"), ("konoha_friendship_value", "D")]:
        ok = name in fields and fields[name][1] == desc and fields[name][0] & 1
        check(ok, f"PlayerVariables.{name} ({desc}) publico")
    check(any(n == "syncPlayerVariables" and d == "(Lnet/minecraft/world/entity/Entity;)V" and a & 1 for a, n, d in pv["methods"]),
          "PlayerVariables.syncPlayerVariables(Entity) publico")
    cap = [(a, n, d) for a, n, d in mv["fields"] if n == "PLAYER_VARIABLES_CAPABILITY"]
    check(cap and cap[0][0] & 1 and cap[0][0] & 8 and cap[0][2] == "Lnet/minecraftforge/common/capabilities/Capability;",
          "NarutotoModVariables.PLAYER_VARIABLES_CAPABILITY public static Capability")

    # nomes usados no NarutoBridge/Clan devem coincidir com os verificados acima
    src = open(os.path.join(JAVA, "com/narutotoaddon/clanexpansion/bridge/NarutoBridge.java")).read()
    used = set(re.findall(r'(?:getDouble|getBool|setDouble|field)\((?:[a-z]+, )?"([a-z_]+)"', src))
    for u in used: check(u in fields, f"campo '{u}' usado no NarutoBridge existe no JAR")
    clan_src = open(os.path.join(JAVA, "com/narutotoaddon/clanexpansion/clan/Clan.java")).read()
    for f in re.findall(r'"(if_show_[a-z]+)"', clan_src): check(f in fields, f"flag '{f}' existe no JAR")
    check('"ninja_level"' not in src, "ninja_level nao e usado para definir rank")

    # 2) conquistas, estrutura e entidades
    for adv in ["genin", "chunin", "jonin", "hokage", "kazekage", "raikage", "mizukage", "tsuchikage",
                "uchiha_clan", "uzumaki_clan", "hyuga_clan", "nara_clan"]:
        check(f"data/narutoto/advancements/{adv}.json" in names, f"conquista narutoto:{adv} existe")
    check("data/narutoto/worldgen/structure/konoha_village.json" in names, "estrutura narutoto:konoha_village existe")
    ent = classinfo(jar.read("net/mcreator/narutoto/init/NarutotoModEntities.class"))["strings"]
    java_all = "\n".join(open(f).read() for f in glob.glob(JAVA + "/**/*.java", recursive=True))
    clan_ids_src = open(os.path.join(JAVA, "com/narutotoaddon/clanexpansion/clan/ClanService.java")).read() + clan_src
    bridge_ids = set(re.findall(r'"([a-z_0-9]+_npc(?:_[0-9])?|konoha_(?:genin|chunin|jonin|anbu))"', clan_ids_src))
    for e in sorted(bridge_ids):
        check(e in ent, f"entidade narutoto:{e} registrada no JAR")

    # 3) chaves de traducao
    lang = json.load(open(os.path.join(RES, f"assets/{M}/lang/pt_br.json"), encoding="utf-8"))
    check(lang == json.load(open(os.path.join(RES, f"assets/{M}/lang/en_us.json"), encoding="utf-8")), "pt_br == en_us")
    for k in set(re.findall(r'"([a-z_]+\.' + M + r'\.[^"]*)"', java_all)):
        k = k.lstrip('!')
        if k.endswith('.'): check(any(x.startswith(k) for x in lang), f"prefixo de chave '{k}' tem entradas")
        else: check(k in lang, f"chave '{k}' existe no lang")
    mission_ids = re.findall(r'add\("([a-z_]+)"', open(os.path.join(JAVA, "com/narutotoaddon/clanexpansion/mission/Missions.java")).read()) + ["exterminio", "revolta"]
    for i in mission_ids:
        check(f"mission.{M}.{i}.name" in lang and f"mission.{M}.{i}.desc" in lang, f"missao {i} traduzida")
    tech_src = open(os.path.join(JAVA, "com/narutotoaddon/clanexpansion/tech/ClanTechnique.java")).read()
    for i in re.findall(r'\("([a-z_0-9]+)", Clan\.', tech_src):
        check(f"tech.{M}.{i}.name" in lang and f"tech.{M}.{i}.desc" in lang, f"tecnica {i} traduzida")
    for c in ["uchiha", "uzumaki", "hyuga", "nara"]:
        for n in range(1, 5): check(f"npc.{M}.dialog.{c}.{n}" in lang, f"dialogo {c}.{n}")
        check(f"npc.{M}.train_done.{c}" in lang and f"npc.{M}.elder_talk.{c}" in lang, f"textos de {c}")

    # 4) advancements do addon
    adir = os.path.join(RES, f"data/{M}/advancements")
    ids = {os.path.basename(f)[:-5] for f in glob.glob(adir + "/*.json")}
    for a in ["root", "join_clan", "jonin_rank", "clan_leader", "clan_missions", "traitor", "revolt"]:
        check(a in ids, f"advancement {a}")
    for f in glob.glob(adir + "/*.json"):
        d = json.load(open(f, encoding="utf-8"))
        par = d.get("parent")
        check(par is None or par.split(":")[1] in ids, f"{os.path.basename(f)}: parent valido")
        check(d["display"]["title"]["translate"] in lang, f"{os.path.basename(f)}: titulo traduzido")
    for k in re.findall(r'Achievements\.[A-Z]+', java_all): pass
    for v in re.findall(r'public static final String [A-Z]+ = "([a-z_]+)";', open(os.path.join(JAVA, "com/narutotoaddon/clanexpansion/clan/Achievements.java")).read()):
        check(v in ids, f"Achievements usa advancement existente: {v}")

    # 5) skins
    try:
        from PIL import Image
        for c in ["uchiha", "uzumaki", "hyuga", "nara"]:
            for i in range(5):
                im = Image.open(os.path.join(RES, f"assets/{M}/textures/entity/clan_{c}_{i}.png"))
                check(im.size == (64, 64), f"skin {c}_{i} 64x64")
    except ImportError:
        print("Pillow ausente: skins nao verificadas")

    # 6) registros duplicados
    reg = re.findall(r'register\("([a-z_]+)"', java_all)
    check(len(reg) == len(set(reg)), f"registros de entidade/itens sem duplicata: {reg}")
    print(f"\n{oks} verificacoes OK, {len(fails)} falhas")
    return 1 if fails else 0

if __name__ == "__main__":
    sys.exit(main(sys.argv[1]))
