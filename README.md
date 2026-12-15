# NarutoTo integrado (Parte 10)

Quatro mods independentes para Minecraft 1.20.1 / Forge 47.4.10 / Java 17, para o Narutoto 0.4.1:

| Pasta | mod id | Origem |
|---|---|---|
| `uchiha-ultimate/` | `uchiha_ultimate` | Partes 1 a 6 (Susanoos, Mangekyou, Kamui, Rinnegan, Edo Tensei, transplantes e olhos) |
| `clan-expansion/` | `narutoto_clanexpansion` | Parte 7 |
| `ninja-wars/` | `nwar` | Parte 8 (Kages, diplomacia, guerras) |
| `narutoto-ui/` | `narutoto_ui` | Parte 9 (HUD, efeitos) |

Pendente por decisao do autor: Akatsuki, Hiraishin, Carreira Ninja, Juubi e Jutsu Slots (arquivos ainda nao recebidos).

## Compilar
Pelo GitHub Actions (`.github/workflows/build.yml`): Java 17, Gradle 8.8, `gradle --no-daemon clean build --stacktrace`.
JARs em `<modulo>/build/libs/`. O JAR do Narutoto esta em `libs/` e so e usado para compilar.

## Verificadores que rodam sem Minecraft
```
bash uchiha-ultimate/tools/logic-tests/run.sh
sh narutoto-ui/tools/testar.sh
python3 clan-expansion/tools/verify_project.py libs/narutoto-0_4_1-forge.jar
java tools/SyntaxCheck.java uchiha-ultimate/src clan-expansion/src ninja-wars/src ninja-wars/test narutoto-ui/src
python3 tools/ValidateResources.py
java narutoto-ui/tools/VerificarReflexao.java .
```
Nada disto substitui a compilacao no GitHub nem os testes dentro do Minecraft.

Progresso da integracao: `INTEGRACAO_PROGRESSO.md`.
