#!/usr/bin/env python3
"""Valida JSON (.json/.mcmeta), mods.toml e a coerencia basica de cada modulo. Uso: python3 tools/ValidateResources.py"""
import json, os, sys, tomllib
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
MODS = {"uchiha-ultimate": "uchiha_ultimate", "clan-expansion": "narutoto_clanexpansion", "ninja-wars": "nwar", "narutoto-ui": "narutoto_ui"}
bad = 0; njson = 0
for mod, mid in MODS.items():
    res = os.path.join(ROOT, mod, "src/main/resources")
    for d, _, fs in os.walk(res):
        for f in fs:
            if f.endswith((".json", ".mcmeta")):
                njson += 1
                try: json.load(open(os.path.join(d, f), encoding="utf-8"))
                except Exception as e: bad += 1; print("JSON INVALIDO", os.path.relpath(os.path.join(d, f), ROOT), e)
    toml = os.path.join(res, "META-INF/mods.toml")
    raw = open(toml, encoding="utf-8").read().replace("${file.jarVersion}", "0")
    t = tomllib.loads(raw)
    ids = [m["modId"] for m in t["mods"]]
    if ids != [mid]: bad += 1; print("MOD ID inesperado em", mod, ids)
    deps = t.get("dependencies", {}).get(mid, [])
    print(f"{mod}: modId={ids} dependencias={[d['modId']+('*' if d['mandatory'] else '?') for d in deps]}")
print(f"JSON analisados: {njson} | problemas: {bad}")
sys.exit(1 if bad else 0)
