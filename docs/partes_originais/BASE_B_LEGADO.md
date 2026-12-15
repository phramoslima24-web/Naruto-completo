# Base B (legado) — guia para a conta de integração final

A Base B é a versão anterior do projeto, que convivia no mesmo ZIP com a Base A. Ela está **intacta** em `legacy_base_b/` e **fora da compilação** (`src/main` só tem `com.uchihaultimate.*`).

## Conteúdo arquivado
| Pasta | O que é | Parte relacionada | Observação |
|---|---|---|---|
| `java/br/com/uchihaultimate/**` | 2º `@Mod uchiha_ultimate`, `UuRegistry`, mixins (`Kamui*`, `NpcDropMixin`…) | integração/3 | **Dois `@Mod` com o mesmo id não podem coexistir.** Reaproveite só o que for de recurso. |
| `java/com/edotensei/**` | Edo Tensei + olhos antigos (`EyeManager`) | 5 | `eyes/` foi **substituído** pelo `core/` da Base A. Só `edotensei` (entidades, rolo) deve ser portado. |
| `java/com/narutotoaddon/mangekyou/**` | Mangekyou antigo (`MangekyouBridge`, `Implants`) | 2 | Duplicado pela Base A (`com.uchihaultimate.mangekyou`). Não portar. |
| `java/com/kamuiprison/**`, `java/dev/rinneganpaths/**` | Prisão do Kamui, Seis Caminhos | 3, 4 | Dependem de registros próprios; portar com o registro para o `ModRegistry`/novo registry da Base A. |
| `java/com/uchihahyuga/evolution/**` | Uchiha-Hyuuga (Byakugan em Uchiha, fases, modo combinado) | 6/7 | Ver abaixo. |
| `resources/**` | assets/data dos namespaces `edotensei`, `narutoto_mangekyou` e dados/texturas `uchiha_ultimate` órfãos (spawns de Hashirama/Hiruzen/Madara/Obito/Shisui/Tobirama, dimensão da prisão, receitas, rolo Edo Tensei, tag `konoha_ninja`, texturas dos Seis Caminhos, `rinne_sharingan` item) | 3–5 | Voltam para `src/main/resources` **junto** com o registro correspondente (senão o mundo reclama de entidade/item desconhecido). |
| `resources/assets/uchiha_ultimate/lang_original/` | idiomas originais antes da migração | todas | Contém as chaves da Base B (kamui, edotensei, paths…). Mescle no lang atual sem remover `message/eye/screen.uchiha_ultimate.*`. |
| `docs_originais/` | README, REGRAS, AUDITORIA etc. da Base B | — | Contém a regra de EMS e o sorteio "sem repetir" (ver abaixo). |
| `uchiha_ultimate.mixins.json`, `obito_manguekyou.mixins.json` | mixins | 3 | O build atual **não** declara `MixinConfigs`; reativar junto com o `build.gradle` (dependência `org.spongepowered:mixin`). |

## Pontos que exigem decisão
1. **Módulo Hyuuga (`com.uchihahyuga.evolution`)**: o canal dele `uchiha_ultimate:main` **colide** com o `UUNetwork.CH`. Na Base A, "Uchiha com Byakugan transplantado" já é o estado normal (um olho Sharingan + um Byakugan via `EyeData`), e o estado antigo `uhe_data.transplanted` é migrado em `EyeService.initialize`. **Não portado**: fases do Byakugan para Uchiha, "modo combinado" Byakugan+Rinne e `RinneCompat` (dependem do mod externo `rinnesharingan` e de `if_sharigan == 4`). Se a Parte 7 quiser isso, reescreva sobre `EyeData`/`UUNetwork` (mensagens novas **no fim** do `register()`), nunca com outro canal/flag paralelo.
2. **Regras do sorteio**: a Base B re-sorteava ao recuperar a visão sem repetir o Mangekyou anterior; a Base A sorteia **uma única vez, permanente** (`EyeRules.ensureAwakened`). Isso é da Parte 2; esta parte **não** mudou. A regra de EMS da Base B (Itachi sorteado → Madara) **foi** incorporada (Parte 6).
3. **Rinne Sharingan como item** (`rinne_sharingan`) e poderes dele estão na Base B; na Base A o Rinne é um estado (`EyeData.rinneUnlocked`) com poderes em `RinneAbilities`.
4. **Chaves de NBT legadas** lidas (nunca escritas): `edotensei_eyes`, `mkaddon_eyes/implant/awakened/blind_mask`, `uhe_data`.
5. `gradle.properties` da raiz diz Forge 47.3.0; o `build.gradle` (que vale) usa 47.4.10. Não foi alterado.
