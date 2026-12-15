# Relatório técnico – NarutoTo Clan Expansion v1.1.0 (revisão da Parte 7)

## 1. Resumo
Revisão completa do addon contra o **JAR narutoto-0_4_1-forge.jar** (bytecode, não só as fontes descompiladas).
Foram encontrados e corrigidos **2 erros de integração com o NarutoTo**, **1 erro de conquista** e vários riscos de
duplicação/persistência. Nenhuma missão, NPC ou sistema foi removido. O JAR original não foi alterado.

**Limite honesto desta entrega:** o código **não foi compilado** e **não foi executado no Minecraft** (ver §8 e §9).

## 2. Verificação da reflexão (NarutoBridge) contra o JAR 0.4.1
Verificado lendo o bytecode de `NarutotoModVariables.class` e `NarutotoModVariables$PlayerVariables.class`:

| Uso no addon | No JAR 0.4.1 | Resultado |
|---|---|---|
| `NarutotoModVariables.PLAYER_VARIABLES_CAPABILITY` | `public static final Capability` | OK |
| `if_show_uchiha / uzumaki / hyuga / nara` | `public boolean` | OK |
| `have_clan` | `public boolean` | OK (lido só para referência) |
| `show_rank`, `money`, `chakra`, `konoha_friendship_value` | `public double` | OK |
| `PlayerVariables.syncPlayerVariables(Entity)` | `public void` | OK |
| `ninja_level` | `public double` | **não é mais usado para rank** (ver §3) |

Também confirmados no JAR: conquistas `narutoto:genin/chunin/jonin/hokage/kazekage/raikage/mizukage/tsuchikage` e
`narutoto:uchiha_clan/uzumaki_clan/hyuga_clan/nara_clan`; estrutura `narutoto:konoha_village`; entidades
`uchiha_npc_1/2/3, hyuga_npc, neji_npc, itachi_npc, sasuke_npc, konoha_genin/chunin/jonin/anbu, kakashi_npc, iruka_npc,
might_guy_npc, ten_ten_npc, tsunade_npc, jiraiya_npc, minato_npc`. Script reexecutável: `tools/verify_project.py`
(saída em `tools/verify_output.txt`: **264 verificações, 0 falhas**).

## 3. Correções feitas
1. **Clã nativo (crítico).** No NarutoTo, `BecomeXProcedure` marca `have_clan` e concede a conquista `narutoto:<clã>_clan`;
   `IfShowBugProcedure` espelha a conquista na flag `if_show_<clã>`; `FixRevokeBugProcedure` zera a flag se a conquista for
   revogada. Antes o addon lia só a flag. Agora: **flag OU conquista concluída**, mesma prioridade do `ReturnClanProcedure`.
2. **Graduação (crítico).** `ninja_level >= 10/20/30` são apenas os **requisitos para prestar o exame** com o Iruka
   (`IrukaGenin/Chunin2/JoninProcedure`), não o rank. O addon tratava nível 30 como Jounin, liberando o Extermínio a quem não
   passou no exame. Agora o rank vem de `show_rank` (1 genin, 2 chunin, 3 jonin, 4 kage) e das conquistas.
3. **Conquista "Mestre do Clã"** nunca era concedida (ID do código `jounin_rank` ≠ arquivo `jonin_rank.json`). Corrigido; o
   verificador agora cruza IDs do código com os arquivos.
4. **Saída falsa do clã** por leitura transitória nula das variáveis (login/respawn): `tickPlayer` agora ignora o tick
   quando as variáveis do NarutoTo ainda não existem.
5. **Bairros sem duplicação:** o bairro é registrado como construído *antes* de construir (exceção/crash não reconstrói);
   construção idempotente (placas e população inicial não repetem se já existirem); planejamento recusa sobreposição com
   bairros existentes/planejados e com **qualquer outra estrutura**; 9 pontos de amostragem de terreno; recuo de 1 min entre
   tentativas e **modo relaxado** após 3 falhas; segunda distância (3x) caso o lado próximo esteja ocupado.
6. **População:** só repõe NPCs quando todo o bairro está carregado (evita contar NPCs de chunks descarregados e criar
   excesso); limite de 40 NPCs; raio de perambulação 24 (antes 32, podia sair da área contada).
7. **Penalidade de amizade com Konoha** na revolta: −300 → −60 (os limiares do NarutoTo são −5/15/40; −300 era desproporcional).
8. **Técnicas:** pets do próprio jogador não são alvo; recargas liberadas ao sair.
9. **Cliente:** estado do HUD é limpo ao sair do mundo (não mostra clã do mundo anterior).
10. **Compatibilidade com outros addons:** comando alias `/clanexpansion` (mesma árvore de `/clan`); tags públicas
    `ce_clan_<id>` (marca um NPC de outro addon como membro do clã) e `ce_konoha_ninja` (marca ninja de Konoha).

## 4. Lista de registros
- Entidade: `narutoto_clanexpansion:clan_npc` (única; 4 clãs × papéis × 5 skins). Sem itens, blocos, abas ou sons.
- Capability de jogador: `narutoto_clanexpansion:clan_data` (copiada em `PlayerEvent.Clone`).
- SavedData (overworld): `narutoto_clanexpansion` (líderes, hostilidade, revoltas, bairros construídos/planejados, vilas já tratadas).
- Canal de rede: `narutoto_clanexpansion:main` v1, pacote `SyncPacket` (servidor→cliente).
- Overlay de HUD: `clan_hud`. Comandos: `/clan`, `/clanexpansion`, `/missão`, `/missao`.
- Conquistas: `narutoto_clanexpansion:{root, join_clan, jonin_rank, clan_leader, clan_missions, traitor, revolt}`.
- Eventos próprios (Forge bus): `JoinEvent, GradeChangeEvent, LeaderChangeEvent, MissionEvent, ReputationEvent, HostilityEvent, TraitorEvent`.
- Assets: `lang/pt_br.json` e `en_us.json` (247 chaves), 20 skins 64x64, `pack.mcmeta`.
- Tags de entidade reconhecidas: `ce_clan_uchiha|uzumaki|hyuga|nara`, `ce_konoha_ninja`; tag que o addon aplica: `narutoto_clanexpansion_label` (placas).
- Nenhum registro duplicado (verificado pelo script).

## 5. Dependências
Minecraft 1.20.1 · Forge 47.2.0 (47.x) · Java 17 · NarutoTo ≥ 0.4.1 (obrigatório, `ordering=AFTER`) · GeckoLib 4.4.9
(no classpath de compilação; opcional em runtime, pois o addon não usa GeckoLib). Gradle 8.1.1 (wrapper), ForgeGradle [6.0,6.2),
mappings oficiais 1.20.1. Sem dependência de compilação nas classes do NarutoTo (reflexão).

## 6. Persistência e multiplayer
- Jogador: clã em cache, título de Ancião, reputação, missão ativa/progresso, traidor (permanente), histórico (comum limitado a 60;
  permanente sem limite), conclusões e recargas — NBT da capability, sobrevivem a morte, dimensão e reinício.
- Mundo: líder oficial, posição perante Konoha, hostilidade, revolta (progresso, participantes, contribuições, concluída) e bairros.
- NPCs: clã, papel, skin, nome, relação, aliado da revolta (com validade em `gameTime`), casa — gravados na entidade.
- Rede: estado enviado no login, respawn, mudança de dimensão, a cada mudança relevante e a cada 30 s.
- Em memória (não persiste, por design): recarga das técnicas.

## 7. Compatibilidade com outros addons de clãs
- Não há segundo sistema de clãs: só os 4 clãs nativos; jogadores de outros clãs (ex.: Otsutsuki/Namikaze/Senju do cl-s-main)
  não são afetados e não recebem serviços deste addon.
- Namespaces próprios em tudo; o comando raiz `/clan` pode ser compartilhado (nós de comandos do Brigadier se fundem), e
  `/clanexpansion` garante acesso mesmo se houver colisão de subcomandos.
- **Não verificado:** o `cl-s-main.zip` não foi enviado nesta etapa; a coexistência real não foi testada.

## 8. Resultado do GitHub Actions
**Não executado.** Não tenho acesso a um repositório GitHub nem a rede para o Maven do Forge/Gradle neste ambiente.
O workflow (`.github/workflows/build.yml`) foi validado apenas quanto à sintaxe YAML. Resultado real: pendente (ver §10).

## 9. Testes realizados
| Teste | Resultado |
|---|---|
| Bytecode do JAR: 10 campos, 1 método e 1 campo estático usados por reflexão | OK |
| IDs de conquistas, estrutura e 18 entidades do NarutoTo | OK |
| Sintaxe Java de todos os 37 arquivos (tree-sitter) | OK |
| 144 imports externos: 109 confirmados em código real do 1.20.1 (fontes NarutoTo + Mangekyou); 35 padrão do 1.20.1 conferidos manualmente | OK |
| Chaves de tradução usadas no código × `pt_br.json` | OK (0 ausentes) |
| Conquistas: JSON, hierarquia de pais, IDs usados no código | OK (achou o bug do `jonin_rank`) |
| Skins 64x64, sem registros duplicados, workflow YAML | OK |
| **Compilação (`./gradlew build`)** | **NÃO executada** |
| **Execução no jogo (cliente/servidor dedicado)** | **NÃO executada** |

## 10. Pendências
1. Rodar o GitHub Actions e corrigir eventuais erros de API de membros (não há compilador do Forge aqui).
2. Teste em jogo: construção dos bairros numa Konoha real (aparência/portas, altura do terreno), comportamento e carga dos ~130 NPCs.
3. Confirmar `startsForStructure(ChunkPos, Predicate)` e `Level.hasChunksAt(BlockPos, BlockPos)` na compilação (APIs usadas de memória).
4. Testar coexistência com `cl-s-main.zip`, Ninja Wars e demais addons.
5. Ninjas de Konoha só reagem a clãs hostis se a IA do NarutoTo permitir atacar (o addon define o alvo; o ataque depende deles).
6. Balanceamento (recompensas, recargas, custo de chakra) sem playtest.
