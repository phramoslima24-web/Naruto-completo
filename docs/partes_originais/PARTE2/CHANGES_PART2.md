# Parte 2/9 - Mangekyou Sharingan: alteracoes

Base: `narutoto-mangekyou-addon-main` (addon 2.9.1). Nada do codigo do NarutoTo 0.4.1 foi modificado.
NAO tocados (outras partes): Susanoo (`Susanoo*`, `CharacterSusanoo`, `Yata*`), Kamui/Obito (`NativeKamui`, `ObitoHandler`), Edo Tensei.

## Arquivos CRIADOS
- `java/.../TempState.java` - NoAI/NoGravity temporarios com marcador no NBT + guarda ao carregar entidade.
- `java/.../ActivationFx.java` - particulas de abrir/fechar Mangekyou (servidor).
- `java/.../MangekyouClientConfig.java` - config de cliente (`eyeGlow`).
- `assets/narutoto_mangekyou/textures/entity/mangekyou_{eyes,eternal}_<id>_glow.png` (11 mascaras).
- `PART2/` - este documento, `validate_part2.py`, `make_eye_glow.py`, `part2_final.patch` (fora do ZIP, ao lado dele).

## Arquivos MODIFICADOS (pontos de merge)
| Arquivo | Mudanca |
|---|---|
| `MangekyouAddon.java` | +1 registro de `TempState` no barramento; +1 `registerConfig(CLIENT)` |
| `Net.java` | `VERSION` "2"->"3"; +1 pacote `SelectEyePacket` no FIM (id 4). Outras partes que adicionarem pacotes devem usar ids seguintes e subir a versao |
| `MangekyouConfig.java` | +`ACTIVATION_FX`, +`TIMESTOP_ENDS_ON_EYE_CLOSE` |
| `Implants.java` | StartTracking sempre envia; +StopTracking; limite de troca de olho (10 ticks); `setActive` valida/avisa; transicoes de estagio (so 2/3 contam, 4=Rinnegan nao) + `ActivationFx` |
| `ClientState.java` | +`clear()`, +`stageAge()` |
| `ClientEvents.java` | +logout limpa estado; +reload listener; +seletor de olho no menu de dojutsu (`slotsTop` desce a fileira). Renderers de Susanoo intactos |
| `EyeLayer.java` | brilho emissivo (`RenderType.eyes`), fade/flash, z-offset 0.0005->0.0012, fallback de textura, cache `clearCache()` |
| `AbilityHandler.java`, `AbilityScheduler.java`, `RinneAbilities.java` | `setNoAi` -> `TempState.disableAi/restoreAi` |
| `TimeStopHandler.java` | `TempState` p/ gravidade; `isActive(dim)`; termina se dono fecha Mangekyou/sai da dimensao |
| `IzanamiHandler.java` | +`isTrapped(Entity)` (o Izanami nao e desfeito pelo TempState) |
| `lang/pt_br.json`, `lang/en_us.json` | +`implant.narutoto_mangekyou.obito` |
| `README.md` | secao Parte 2 anexada |

## Registros / IDs
- Itens, blocos, entidades: NENHUM novo. Ids existentes intactos.
- Rede: canal `narutoto_mangekyou:main`, versao "3"; ids 0 Sync, 1 Learn, 2 SusanooAction, 3 UseJutsu, **4 SelectEye (novo registro)**.
- Configs novas: `effects.activationFx`, `effects.timeStopEndsOnEyeClose` (common); `eyes.eyeGlow` (client).
- NBT na entidade/jogador: `mkaddon_tmp_noai`, `mkaddon_tmp_nograv`, `mkaddon_switch_tick`.
- Dependencias: nenhuma nova (Forge 47.2.0, GeckoLib 4.4.9 ja no build.gradle; APIs usadas: vanilla + Forge).

## Para o integrador (achados fora da Parte 2)
- `NativeKamui` e `ObitoHandler` tem `@SubscribeEvent` estatico mas NAO estao registrados em `MangekyouAddon` (handlers inertes).
- Faltam traducoes: `jutsu.mkaddon.{kamui_*,mode_*,truth_seeking_balls}`, `msg.narutoto_mangekyou.{mode_*,balls_need_jinchuuriki}`.
- Codigo morto inerte: `EyeCost`, `EyeDrops`, pacote `mangekyouizanagi` (excluido do jar pelo build.gradle).

## Ajuste pos-entrega: Mangekyou Eterno e cegueira
- `Implants.blind()` nao tem mais a isencao do Eterno: Izanagi e Izanami cobram a visao do olho usado em qualquer estagio (2 ou 3).
- Removida a cura automatica da cegueira pelo Eterno (tick de `Implants`). A visao so volta com o Mangekyou do MESMO personagem, como antes do Eterno.
- Chaves `msg...eternal_no_blind` e `eternal_sight_restored` ficaram sem uso no lang (inofensivas). `Implants.eternal()` continua publico.

## Revisao da Parte 2 (segunda passada)
Conferido contra a base original (SHA-256 identico ao `narutoto-mangekyou-addon-main.zip` enviado). O patch anterior
(`part2_final.patch` (fora do ZIP, ao lado dele)) aplicava limpo, mas NAO incluia os 11 `*_glow.png` nem o README; o patch final (`part2_final.patch`,
gerado com `git diff --binary`) inclui tudo.

Correcoes novas:
| Arquivo | Correcao |
|---|---|
| `AbilityHandler.java` | `use()` ignora jogador morto/espectador; um 2o Tsukuyomi no mesmo alvo mantem o registro de que a IA e nossa (antes a IA nunca voltava) |
| `IzanamiHandler.java` | ao prender um mob cuja IA estava desligada so temporariamente (Tsukuyomi/casulo), o Izanami assume a posse (antes ficava sem dono) |
| `Implants.java` | `onClone` preserva as recargas `mkaddon_cd_*` (morrer nao zera mais Izanagi/Izanami/Tempo Parado/etc.) |
| `lang/pt_br.json`, `lang/en_us.json` | removidas as chaves orfas `eternal_no_blind` e `eternal_sight_restored` |

Sem mudanca (revisado e coerente): `AbilityScheduler`, `IzanagiHandler`, `BlackFire*` (Amaterasu), `SelectEyePacket`/`SyncImplantPacket`/`UseJutsuPacket`,
chakra (`Bridge` le/grava `chakra` do Narutoto; `chakra_cost` na base e so exibicao, sem cobranca dupla).
