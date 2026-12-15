# NarutoTo – Clan Expansion (Parte 7/9)

Addon **independente** para o **NarutoTo 0.4.1** (Minecraft 1.20.1, Forge 47.2.0, Java 17).
Não modifica, substitui nem exige alterações no JAR original do NarutoTo.

Adiciona, para os clãs **Uchiha, Uzumaki, Hyuga e Nara**: bairros em Konoha, NPCs com hierarquia,
líderes, reputação, missões, técnicas exclusivas, eventos, conquistas e duas missões especiais
(*Extermínio do próprio clã* e *Revolta contra a vila*).

## Instalação

1. Coloque na pasta `mods/` (cliente **e** servidor): `narutoto-0_4_1-forge.jar`, GeckoLib 4.4.9 e o JAR deste addon.
2. Inicie o jogo. O mod é obrigatório nos dois lados (há sincronização por rede).

## Compilação (GitHub Actions)

1. Crie um repositório e envie o conteúdo desta pasta (branch `main`).
2. O workflow `.github/workflows/build.yml` compila com JDK 17 e publica o JAR como *artifact* `NarutoTo_ClanExpansion-jar`.
3. Localmente: `./gradlew build` (JDK 17). O JAR sai em `build/libs/`.

O addon **não precisa** do JAR nem das fontes do NarutoTo para compilar: todas as variáveis do NarutoTo
são lidas por **reflexão** (`bridge/NarutoBridge.java`).

## Como funciona

### Integração com o NarutoTo (sem segundo sistema de clãs)
- O clã do jogador vem das flags já existentes: `if_show_uchiha`, `if_show_uzumaki`, `if_show_hyuga`, `if_show_nara`.
- Clã: flag `if_show_<clã>` **ou** conquista `narutoto:<clã>_clan` (é assim que o NarutoTo atribui o clã; ver `RELATORIO_TECNICO.md`).
- Graduação ninja: `show_rank` (1 Genin, 2 Chunin, 3 Jounin, 4 Kage) e conquistas `narutoto:genin/chunin/jonin/*kage`.
  **Jounin ou superior** = rank 3+. `ninja_level` não define rank (10/20/30 são só requisitos do exame).
- Dinheiro (`money`), amizade com Konoha (`konoha_friendship_value`) e chakra (`chakra`) também por reflexão.
- NPCs existentes reconhecidos como membros de clã (para missões de abate): `uchiha_npc_1/2/3`, `itachi_npc`, `sasuke_npc`
  (Uchiha), `hyuga_npc`, `neji_npc` (Hyuga). Ninjas de Konoha: `konoha_genin/chunin/jonin/anbu`, `kakashi_npc`, `iruka_npc`,
  `might_guy_npc`, `ten_ten_npc`, `neji_npc`, `tsunade_npc`, `jiraiya_npc`, `minato_npc`.
- Os dados do addon ficam em **capability própria** (`narutoto_clanexpansion:clan_data`) e em `SavedData` do mundo.

### Bairros (sem coordenadas fixas)
- O addon detecta estruturas `narutoto:konoha_village` já geradas quando um jogador se aproxima (raio de 6 chunks).
- Escolhe um lado livre da estrutura (leste/oeste/sul/norte, +16 blocos da borda), sem água e com terreno razoável,
  e agenda **quatro bairros** (30x30) em grade 2x2. A construção acontece ao longo dos ticks, quando os chunks estão carregados.
- O plano é persistido: reiniciar o servidor no meio da construção não duplica nem perde bairros.
- Cada bairro tem: portão com nome flutuante, casas de moradores, residência do Ancião, **residência do Líder**,
  **salão de missões**, **campo de treinamento**, poço, lampiões e NPCs.
- População: cada bairro mantém ~32 NPCs (Líder, Ancião, Responsável por Missões, Instrutor, Jounin, Chunin, Genin,
  moradores) e repõe os que morrem (necessário para a missão de extermínio).

### NPCs
Um único tipo de entidade (`narutoto_clanexpansion:clan_npc`) serve aos quatro clãs (papel, clã e skin sincronizados).
Skins próprias geradas em `tools/gen_skins.py`. Comportamentos: andam pelo bairro, conversam e treinam entre si,
abrem portas, defendem-se, têm mentores/equipe/família (mostrados ao conversar) e atacam traidores.
Interação (botão direito), restrita pela hierarquia:

| Papel | Função |
|---|---|
| Responsável por Missões | lista missões da sua graduação com botões **[Aceitar]/[Recusar]**; recebe entregas |
| Instrutor | treino (buffs temáticos + reputação), recarga de 5 min |
| Líder (NPC) | promove a **Ancião** (Jounin com reputação ≥ 500); oferece a liderança (Ancião, rep ≥ 900) |
| Ancião / moradores | diálogos e dicas |

Traidores não recebem serviços e são atacados pelos NPCs do clã; forasteiros só ouvem diálogos.

### Hierarquia, reputação e progressão
Graduações: Membro → Genin → Chunin → Jounin (espelham o NarutoTo) → **Ancião** → **Líder**.
Reputação com o próprio clã: −1000 a 1000 (Inimigo, Desconfiado, Neutro, Respeitado, Honrado, Venerado).
A graduação libera missões e técnicas; reputação baixa pode rebaixar Ancião (< −200) e destituir líder (< −500).

### Missões
16 missões normais (4 por clã, de Membro a Jounin): caçar monstros/criaturas ou entregar itens.
Têm requisito de graduação, recompensa em moedas e reputação, recarga de 10 min por missão, aceitar/recusar/abandonar
e registro de conclusões e histórico. O progresso persiste ao sair do mundo.

### Missões especiais
- **`/clan missão`** – *Extermínio do próprio clã*. Exige clã e **Jounin+** e não ser traidor. Objetivo: derrotar **30 NPCs do mesmo clã**
  (só contam NPCs identificados como membros dele). Ao concluir: **traidor permanente**, reputação cai para o mínimo,
  NPCs do clã tornam-se inimigos, perde técnicas/missões/treino/serviços, registro permanente no histórico e **não repetível**.
  Se era líder, a liderança volta ao NPC.
- **`/missão lider:Revolta contra a vila`** (alias `/missao`) – somente o **líder oficial**. Objetivo: derrotar **40 ninjas de Konoha**.
  `/clan convocar` convida membros (botão **[Participar]** / `/clan participar`) e põe até 6 NPCs do clã como aliados por 10 min.
  Há progresso individual e coletivo. Ao concluir: posição do clã perante Konoha −500, clã **hostil a Konoha**, ninjas de Konoha
  passam a atacar os membros, participantes perdem amizade com Konoha, o líder ganha reputação no clã. Uma vez por clã
  (pode ser cancelada com `/clan revolta cancelar`, o que conta como fracasso).

### Técnicas exclusivas (`/clan tecnica <id>`, lista em `/clan tecnicas`)
Uchiha: Katon Gōkakyū, Tsukuyomi Menor, Sharingan Leitura · Uzumaki: Selo de Contenção, Correntes de Chakra, Selo de Barreira ·
Hyuga: Byakugan, Kaiten, Hakke 64 · Nara: Kagemane, Kage Kubishibari, Kagenui.
Exigem graduação e reputação mínimas, consomem chakra do NarutoTo (se disponível) e têm recarga.

### Eventos (barramento do Forge, sempre no servidor)
`ClanEvents.JoinEvent`, `GradeChangeEvent`, `LeaderChangeEvent`, `MissionEvent` (aceita/recusada/concluída/fracassada),
`ReputationEvent`, `HostilityEvent`, `TraitorEvent`. Os handlers gravam histórico persistente, concedem conquistas,
avisam jogadores e sincronizam o cliente (pacote `SyncPacket` + HUD no canto superior esquerdo).

### Conquistas
Aba "Clãs de Konoha": Sangue do Clã (entrar), Mestre do Clã (Jounin), Voz do Clã (líder), Serviço ao Clã (missão),
Sangue nas Mãos (traidor), Revolta contra Konoha (liderar revolta).

## Comandos
`/clan info | missoes | missão | aceitar <id> | recusar <id> | abandonar | historico | reputacao | tecnicas | tecnica <id> |
assumir | nomear <jogador> | promover <jogador> | rebaixar <jogador> | convocar | participar | revolta [cancelar]`
e `/clan destituir <clã>` (op). Alias de toda a árvore: `/clanexpansion ...`. Todos validam permissão, clã e estado do jogador.
Textos em português (`pt_br.json`; `en_us.json` traz o mesmo texto, pois o addon é em português).

## Estrutura
```
src/main/java/com/narutotoaddon/clanexpansion/
  bridge/   NarutoBridge (reflexão)        clan/     regras, capability, SavedData, eventos, conquistas
  mission/  missões e MissionManager       npc/      entidade, spawner, goals, interações
  world/    bairros (builder/manager)      tech/     técnicas        command/  comandos
  network/  canal + sync                   client/   renderer, HUD
```

## Compatibilidade com outros addons
Outros addons podem marcar NPCs com as tags `ce_clan_<uchiha|uzumaki|hyuga|nara>` (membro do clã) e `ce_konoha_ninja` (ninja de Konoha).

## Verificação
`python3 tools/verify_project.py narutoto-0_4_1-forge.jar` confere reflexão, IDs, traduções, conquistas e skins.

## Observações
- O projeto foi escrito sem acesso ao Maven do Forge no ambiente de desenvolvimento, então a **primeira compilação
  real acontece no GitHub Actions**. Se o build apontar algum erro de API, envie o log para ajuste.
- Em mundos existentes os bairros aparecem quando o jogador chega perto de uma Konoha já gerada.
