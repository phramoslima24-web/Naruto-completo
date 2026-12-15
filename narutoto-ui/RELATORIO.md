# Parte 9 - versão 1.0.2 (finalização)

Base: a Parte 9 v1.0.1, corrigida e não recriada. As Partes 1 a 8 usadas na conferência são as mesmas
do envio anterior (mesmas datas e tamanhos); nenhuma versão nova foi recebida. Se existem versões
corrigidas, envie-as: o verificador (item 5) as confere em segundos.

## 1. Arquivos criados e modificados nesta versão
- alterado: .github/workflows/build.yml
- alterado: README.md
- alterado: build.gradle
- alterado: src/main/java/br/narutoui/Cfg.java
- alterado: src/main/java/br/narutoui/Client.java
- alterado: src/main/java/br/narutoui/ConfigScreen.java
- alterado: src/main/java/br/narutoui/Effects.java
- alterado: src/main/java/br/narutoui/Hud.java
- alterado: src/main/java/br/narutoui/HudEditScreen.java
- alterado: src/main/resources/META-INF/mods.toml
- alterado: src/main/resources/assets/narutoto_ui/lang/en_us.json
- alterado: src/main/resources/assets/narutoto_ui/lang/pt_br.json
- alterado: tools/VerificarReflexao.java
- alterado: tools/testes/Testes.java

## 2. IDs de mods e dependências
Id desta parte: `narutoto_ui` (somente cliente, `displayTest=IGNORE_ALL_VERSION`).

| modId | obrigatório | faixa | fonte do ID |
|---|---|---|---|
| forge | sim | [47,48) | - |
| minecraft | sim | [1.20.1] | igual ao do Narutoto |
| narutoto | sim | [0.4.1,) | mods.toml do jar |
| uchiha_ultimate | não | [1.0,) | `UchihaUltimate.MODID` (Partes 1, 3, 5, 6) |
| narutoto_mangekyou | não | [0,) | `MangekyouAddon.MODID` (Parte 2, mod autônomo) |
| narutoto_clanexpansion | não | [0,) | `ClanExpansionMod.MODID` (Parte 7) |
| narutoto_rinnegan | não | [0,) | `RinneganPathsMod.MODID` (Parte 4) |
| nwar | não | [0,) | `NinjaWarsMod.ID` (Parte 8) |

Nenhuma dependência de compilação além do Forge; GeckoLib não é exigido. IDs de overlay substituídos:
`narutoto_clanexpansion:clan_hud` e `narutoto_rinnegan:narutoto_rinnegan_hud`.

## 3. Integrações (o que foi lido no código de cada parte)
| Parte | O que a Parte 9 usa | Conferido em |
|---|---|---|
| Narutoto 0.4.1 | `PlayerVariables`: chakra, chakra_maximum, if_sharigan (1 Sharingan, 2 Mangekyou, 3 Eterno, 4 Rinnegan), if_byakugan, if_susanoo, senin_mode, eight_gates, if_ninetails, if_kamui_intangible; dimensão `narutoto:kamui_dimension` | `javap` no jar |
| 1 Susanoos | entidade `CharacterSusanoo` (aura e som, por nome da classe); estágio via if_susanoo. Partículas de ativação já vêm do `SusanooManager` (servidor): não são repetidas | fontes |
| 2 Mangekyou | `ActivationFx` já desenha o anel do Mangekyou no servidor: com ela presente só toca som. Tecla H conflita: o painel passou para **O** | fontes |
| 3 Kamui | if_kamui_intangible e troca de dimensão `kamui`. O `PrisonHud` (topo, centro) não foi tocado | fontes |
| 4 Rinnegan | `br.com.narutoto.rinnegan`: `ClientState` (rinnegan, gaki, bodies, COOLDOWNS, selected), `Technique` e `PathId`. Versão embutida `dev.rinneganpaths`: `Abilities.IDS` e `ClientEvents.selected` (campo não público) | verificador |
| 5 Edo Tensei | `ClientReanimationCache.get(int)` e `State.dissolving()` | verificador |
| 6 Olhos | `ClientEyeCache.get(UUID)`, `EyeData` (left, right, activeEye, blindMask); fallback `com.edotensei.eyes` (Base B) | verificador |
| 7 Clãs | `ClientClanData`, `Clan.byId/displayName`, `ClanGrade.byLevel/display`, `ClanService.repTitle`; textos `hud.narutoto_clanexpansion.*` reutilizados | verificador |
| 8 Ninja Wars | botão que chama `br.nwar.mc.Net.requestPanel()` (abre a tela existente) | verificador |

A HUD antiga da Parte 4 e a da Parte 7 só são escondidas quando o painel novo mostrou o bloco completo
naquele quadro (não em F3, não com tela pequena demais, não sem dados). Caso contrário continuam visíveis.
Não integrado: nada de vila/guerra na HUD (a Parte 8 só envia isso ao abrir o painel dela) e nenhum
efeito de habilidade de clã (a Parte 7 não envia esse estado ao cliente).

## 4. Compilação
**Não compilado com Forge neste ambiente.** O ambiente não tem acesso à internet para o Gradle:
`./gradlew build` -> `java.net.UnknownHostException: services.gradle.org`. Não há jar gerado aqui.
O workflow `.github/workflows/build.yml` (Java 17, Gradle 8.8, `gradle --no-daemon clean build --stacktrace`,
envia `build/libs/*.jar`) ainda **não foi executado**. Erros em chamadas à API do Minecraft só aparecem nele.

## 5. Testes realizados (JDK 17, `sh tools/testar.sh`)
- 3523 asserções: ativação/desativação de cada modo sem repetição; grade da tela de configurações de
  160x120 a 960x540 (sem sobreposição e dentro da tela).
- Leitura de estado sem nenhum módulo opcional (com stubs mínimos de Minecraft): sem exceção.
- `java tools/VerificarReflexao.java <fontes>`: 46/46 classes, campos, assinaturas e modificadores conferidos.
- Sintaxe de todas as classes (único erro restante é a ausência de Forge); JSON, mods.toml, traduções
  (pt_br = en_us, sem chave faltando) e arquivos .ogg válidos.

## 6. Testes pendentes no jogo
1. Build no GitHub Actions e carregamento só com Narutoto + Parte 9.
2. Painel (O): abas, rolagem, botão de guerras; sem conflito de tecla.
3. HUD: arrastar, escala, janela pequena e GUI scale 4; chakra/vida corretos.
4. HUD antiga da Parte 4/7 some só quando o bloco existe no painel; F3 e painel desligado.
5. `dev.rinneganpaths.ClientEvents.selected` (acesso reflexivo a campo não público) no carregador do Forge.
6. Cada efeito em primeira e terceira pessoa; volume 0%/100%; intensidade 0%/200%; modo desempenho.
7. Sem duplicação com o anel da Parte 2 e com as partículas do Susanoo.
8. Servidor dedicado sem este mod; entrada em servidor com o mod no cliente.
9. Valores de configuração persistem após reiniciar.

## 7. Para a conta da integração final
1. Mantenha a Parte 9 como jar separado de cliente: não copie classes dela para as outras partes.
2. Partes 1, 3, 5 e 6 usam `uchiha_ultimate` e não coexistem como jars: una o código. A Parte 6 compila
   só `com/uchihaultimate`; Kamui novo (3), `edotensei/reanim` (5) e partículas de Susanoo (1) precisam
   ser trazidos conscientemente. Se a Parte 2 for mantida como mod autônomo, ela tem outro modId.
3. Partes 1 e 5 têm duas classes `@Mod("uchiha_ultimate")` (`com.` e `br.com.uchihaultimate`): resolver.
4. Não ative as duas implementações do Rinnegan juntas sem revisar teclas e efeitos.
5. Após a união, rode `java tools/VerificarReflexao.java <pasta unida>`. Um "FALHOU" indica nome mudado:
   ajuste `State.java`, `Effects.java` ou `HubScreen.java`. Um módulo ausente não causa crash.
6. Mantenha a tecla do painel fora de G, H, B, N, M, J (já usadas) e das teclas do Narutoto.
