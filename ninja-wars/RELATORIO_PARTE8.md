# Relatório técnico — Parte 8: Auditoria e correção do Ninja Wars

Projeto: NarutoTo: Guerras e Kages · Mod ID `nwar` · Minecraft 1.20.1 · Forge 47.2.0 · Java 17 · NarutoTo 0.4.1
Versão do addon: 1.0.0 → **1.1.0**

## 0. Leia primeiro: o que foi e o que NÃO foi verificado

| Item | Situação |
|---|---|
| Pacote `br.nwar.core` (regras de Kage, diplomacia, guerra, recompensas, persistência) | **Compilado** (`javac --release 17 -Xlint:all`, sem avisos) e **testado** (CoreTest original + ExtraTest novo: todos passaram). |
| Pacotes `mc`, `client`, `api` (Forge/Minecraft) | **NÃO compilados.** O ambiente onde trabalhei não alcança o Maven do Forge (`maven.minecraftforge.net` bloqueado), então o ForgeGradle não resolve as dependências. Fiz apenas uma verificação de sintaxe (sem erros) e conferi que nenhum símbolo interno do projeto ficou sem resolução. Erros de API do Minecraft só aparecerão no GitHub Actions. |
| `./gradlew build` | **Não executado** (mesmo motivo). |
| GitHub Actions | **Não executado.** Não tenho repositório nem acesso para enviar o código. O workflow foi ajustado; é preciso enviar o ZIP ao GitHub e conferir a aba Actions. |
| Testes dentro do jogo (multiplayer, tecla J, NPCs, comandos, reinício real do servidor) | **Não realizados.** Ver seção 8. |
| Compatibilidade com o Clan Expansion (Parte 7) | **Não testada** (a Parte 7 não veio no ZIP). Nenhum arquivo dela foi tocado e a API só ganhou métodos novos. |
| Comandos `nnw_addNinjaExperience` / `nnw_addMoney` do NarutoTo | **Não verificados** (o NarutoTo não veio no ZIP). O código os usa como o original. |

## 1. Resumo da auditoria

O projeto original tinha a estrutura certa (regras isoladas em `core`, camada Forge fina), mas várias coisas "existiam" sem funcionar de verdade. Os problemas encontrados e corrigidos:

### 1.1 Núcleo (`core`) — corrigido e testado

| # | Problema encontrado | Correção |
|---|---|---|
| C1 | **Anti-farm não sobrevivia ao reinício**: a tabela de abates recentes só existia em memória; reiniciar o servidor liberava o farm do mesmo alvo. | `recentKills` agora é salvo (formato 2) e limpo por expiração. |
| C2 | **Limite de mobilizados burlável**: contava só as entidades *carregadas*. Chunk descarregado ou reinício = limite zerado = NPCs duplicados. | Registro persistido de mobilizados (`Politics.mobilized`, UUID → guerra/vila), com contagem por vila, remoção na morte, na saída do apoiador e no fim da guerra. |
| C3 | **Save crescia sem limite**: guerras encerradas nunca eram descartadas. | Mantém as `historicoMaximo` mais recentes (padrão 100). IDs continuam únicos. |
| C4 | **Trégua/`alert:`/`mob:` nunca expiravam** no mapa de cooldowns. | Expirados são removidos a cada tick. |
| C5 | **Bônus de vencedor com 1 ponto** (+100 XP e +150 de dinheiro para quem só matou um genin): exploração com contas extras. | Recompensa exige `pontosMinimosRecompensa` pontos (padrão 10). |
| C6 | **Propostas cruzadas** (A→B e B→A ao mesmo tempo) eram aceitas; aceitar uma aliança já existente duplicava registro e anúncio. | Proposta inversa é recusada; aceitar aliança existente retorna erro e descarta a proposta. Aceitar paz de guerra já encerrada também é tratado. |
| C7 | **Nomear Kage por cima** de outro Kage não registrava nem anunciava a saída do anterior; Kage "fantasma" de outra vila era removido em silêncio. | Ambos registrados e anunciados. Continua impossível haver dois Kages na mesma vila ou um Kage em duas vilas. |
| C8 | **Rendição era igual a vitória** no histórico e nos anúncios. | Registro e anúncio próprios (`war_surrender`), seguidos do resultado. |
| C9 | **Dados corrompidos** davam erro sem contexto. | Continua falhando (de propósito: nunca sobrescrever o save com estado vazio), agora com mensagem clara. |
| C10 | Formato de dados sem espaço para evolução. | Formato **2** (acrescenta abates recentes e mobilizados). O **formato 1 continua sendo lido** (testado). Versões futuras/desconhecidas são rejeitadas. |

### 1.2 Camada Forge (`mc`, `client`, `api`) — corrigido, NÃO compilado

| # | Problema encontrado | Correção |
|---|---|---|
| M1 | **Configuração ineficaz**: `Settings` era copiado uma única vez; mudar o `.toml` nunca valia. Só 7 valores eram configuráveis (pontos, validade de proposta etc. eram fixos). | Uma instância compartilhada atualizada em `ModConfigEvent.Loading/Reloading`. Novos campos configuráveis (seção 3). Chaves antigas mantidas. |
| M2 | **Gravação no desligamento**: alterações entre o último `flush` e o `/stop` dependiam de sorte. | `ServerStoppingEvent` faz `flush` antes do save do mundo. |
| M3 | **Todos os Kages removidos** se os advancements de vila não existissem (NarutoTo ausente/ids diferentes): `villageOf` devolvia `null` e `checkMember` interpretava como "mudou de vila" a cada login e a cada 10 s. | `Service.villagesKnown` — sem advancements de vila, ninguém é julgado. |
| M4 | **Vila ambígua** se mais de um advancement de vila estivesse concluído (troca sem revogar o antigo): valia sempre a primeira da lista. | Vale o concedido mais recentemente. Com um único advancement o comportamento é idêntico ao original. *(Hipótese de troca de vila do NarutoTo não verificada.)* |
| M5 | **Ninjas mobilizados mortos não saíam da contagem** (mesmo com C2 resolvido no núcleo, faltava ligar o evento). | `onDeath` desconta mobilizados (por qualquer causa); `cleanup` descarta expirados e reconcilia o registro. |
| M6 | **Objetivo de IA duplicado**: `EntityJoinLevelEvent` pode ocorrer mais de uma vez para o mesmo mob, acumulando `WarTargetGoal`. | Verifica se o objetivo já existe antes de adicionar. |
| M7 | **Desempenho da IA**: cada NPC consultava os 5 advancements do jogador várias vezes por segundo. | Cache de 1 s só no caminho da IA (`villageOfCached`); kills e comandos continuam usando a consulta direta. |
| M8 | **Rede**: sem proteção contra spam de pedidos; decodificação sem limites; a tela era recriada (perdia rolagem) a cada atualização. | Intervalo mínimo de 10 ticks por jogador; limites de abas/linhas; protocolo **v2** (`Request.refresh`, `Snapshot.open/header`). |
| M9 | **Prefixo `[Mundo Ninja]` fixo em português**. | Chave traduzível `nwar.news.prefix`. |
| M10 | `/guerra historico <página inexistente>` não respondia nada. | Mensagem de erro com o número de páginas. |
| M11 | API: só 4 métodos. | Ampliada (seção 4). Assinaturas existentes mantidas. |

### 1.3 Interface

- Resumo do jogador no topo: vila, cargo (Kage) e situação (em paz / guerra aberta / inscrito com pontos / dispensado).
- Aba **Vilas** (antes só "Kages"): Kage, situação (guerra com os dois lados / paz / trégua com minutos), aliadas e rivais de cada vila.
- Aba **Guerras**: lados (com apoiadores), placar e meta, preparação ou tempo restante, inscritos por lado, ranking (20) com marca "(saiu)".
- Aba **Relações**: alianças, rivalidades e propostas com validade; "Nenhuma" quando vazio.
- Aba **Histórico**: últimas 10 guerras encerradas (placar e resultado) + eventos políticos.
- Atualização automática a cada 5 s mantendo aba e rolagem; a tela não reabre se o jogador a fechou; a tecla J também fecha; setas/PageUp/PageDown rolam; botão Fechar; aba atual lembrada. Sem efeitos extras.
- Traduções pt-BR e en-US com as mesmas chaves e o mesmo número de `%s` (conferido por script).

### 1.4 Itens auditados que já estavam corretos (mantidos)

Um Kage por vila e por jogador; remoção do cargo ao mudar de vila; uma guerra por vila; apoiadores só enquanto aliados do líder; abates só entre inscritos de lados opostos e só após a preparação; teto de pontos com NPC; recompensa única e persistida até o jogador estar online; guerras canceladas não pagam nem geram trégua; trégua dobrada para o derrotado; rivalidade automática na vitória; permissões de comandos (`nomear`: OP ou Kage da vila do alvo; `remover` e `encerrar`: OP; demais: Kage); sincronização por pedido do cliente (servidor autoritativo).

### 1.5 Problemas conhecidos que NÃO foram alterados (decisão consciente)

- Um Kage que nunca mais entra no jogo mantém o cargo (não há regra de inatividade; criá-la mudaria o design). O OP resolve com `/kage remover`.
- Contas alternativas ainda podem se ajudar a pontuar entre si; os limites (5 min por alvo, teto de NPC, pontuação mínima) reduzem, mas não eliminam.
- Mensagens traduzíveis aparecem como chave no console de um servidor dedicado (o servidor não carrega arquivos de idioma de mods); os jogadores veem normalmente.
- Se um dos comandos de recompensa do NarutoTo falhar *depois* de existir, a recompensa daquele pagamento se perde: a assinatura de retorno de `performPrefixedCommand` não pôde ser verificada sem o Forge. Enquanto os comandos não existirem, a recompensa permanece pendente (comportamento original).
- O canal de rede exige o addon no servidor e nos clientes (já dito no README).

## 2. Entrega solicitada

### 2.1 ZIP completo
`ninjawars-parte8-corrigido.zip` (contém este relatório).

### 2.2 Relatório técnico
Este arquivo.

### 2.3 Arquivos novos
- `test/ExtraTest.java` — 125 verificações adicionais do núcleo.
- `test/AllTests.java` — executa `CoreTest` e `ExtraTest`.
- `RELATORIO_PARTE8.md` — este relatório.

### 2.4 Arquivos modificados
`build.gradle` (versão 1.1.0; `coreTest` roda `AllTests`) · `.github/workflows/build.yml` (cache do Gradle; `coreTest` antes do `build`) · `README.md` · `src/main/java/br/nwar/core/Politics.java` · `core/Settings.java` · `mc/Service.java` · `mc/Mobilization.java` · `mc/ModConfigs.java` · `mc/Net.java` · `mc/Panel.java` · `mc/WarCommands.java` · `mc/WarEvents.java` · `mc/WarTargetGoal.java` · `client/DiplomacyScreen.java` · `client/ClientHooks.java` · `api/NinjaWarsApi.java` · `lang/pt_br.json` · `lang/en_us.json`

Inalterados: `NinjaWarsMod`, `NationNewsEvent`, `Store`, `ClientKeys`, `Village`, `War`, `Msg`, `test/CoreTest.java` (preservado integralmente), `mods.toml`, `pack.mcmeta`, wrapper do Gradle, `settings.gradle`, `gradle.properties`.

### 2.5 Arquivos removidos
Nenhum. Nenhuma funcionalidade foi removida.

### 2.6 Classes e pacotes
- `br.nwar` — `NinjaWarsMod` (entrada do mod).
- `br.nwar.core` (sem Minecraft) — `Politics` (todas as regras + persistência), `War`, `Village` (registro de vilas), `Settings`, `Msg`.
- `br.nwar.mc` (servidor) — `Store` (SavedData), `Service` (vila do jogador, notícias, pagamento), `WarEvents`, `WarCommands`, `Mobilization`, `WarTargetGoal` (IA), `Net` (rede), `Panel` (textos), `ModConfigs`.
- `br.nwar.client` — `DiplomacyScreen`, `ClientKeys`, `ClientHooks`.
- `br.nwar.api` — `NinjaWarsApi`, `NationNewsEvent`.

### 2.7 Comandos e registros
Comandos (inalterados, exceto o que está anotado): `/kage info|nomear|remover|renunciar` · `/guerra declarar|apoiar|acordo|aceitar|recusar|render|mobilizar|status|historico|participar|sair|convocar|dispensar|encerrar` · `/vila info|painel|alianca propor/aceitar/recusar/encerrar|rivalidade declarar/encerrar`. Mudanças: `/kage info` agora é a lista curta de Kages (o detalhe fica em `/vila info` e no painel); `/guerra historico` avisa página inexistente.
Registros: canal de rede `nwar:main` (versão de protocolo **2**), tecla `key.nwar.panel` (J, categoria `key.categories.nwar`), configuração `SERVER` (`nwar-server.toml`), SavedData `nwar_politics`, objetivo de IA `WarTargetGoal` (prioridade 3 no `targetSelector`), tags de NBT `nwar_war` e `nwar_village` nos mobilizados.
Permissões: OP (nível 2) para `/kage remover` e `/guerra encerrar`; `/kage nomear` para OP ou o Kage da vila do alvo; Kage para as ações diplomáticas; qualquer jogador para consultas, `participar` e `sair`.

### 2.8 Dependências e versões
Minecraft 1.20.1 · Forge 47.2.0 (`net.minecraftforge:forge:1.20.1-47.2.0`) · ForgeGradle `[6.0.16,6.2)` · mappings oficiais 1.20.1 · Java 17 (toolchain) · NarutoTo `[0.4.1,0.5)` obrigatório (só em runtime; não há dependência de compilação) · nenhuma biblioteca adicional.

## 3. Configuração (`<mundo>/serverconfig/nwar-server.toml`)

`[guerra]`: `preparacao` (s), `duracao` (min), `tregua` (min), `meta`, `limiteNpc`, `intervaloMobilizacao` (s), `maximoMobilizados` — *existentes, valores padrão mantidos* — e novos: `validadeProposta` (10 min), `intervaloAposAlianca` (10 min), `intervaloMesmoAlvo` (300 s), `pontosMinimosRecompensa` (10), `historicoMaximo` (100).
`[pontos]` (novo): `jogador` 10, `kage` 30, `genin` 2, `chunin` 4, `jonin` 7, `anbu` 10 — os mesmos valores que eram fixos.

## 4. API para outros addons (somente leitura, servidor, thread principal)

Mantidos: `villageOf`, `kageOf`, `areAllied`, `areAtWar`, evento `NationNewsEvent`.
Novos: `villages()`, `isKage`, `areRivals`, `alliesOf`, `rivalsOf`, `activeWar` → `WarInfo` (cópia imutável), `isEnrolled`. Os retornos são cópias. Novas vilas continuam via `Village.register(...)` mais as traduções.

## 5. Resultado da compilação

- Núcleo + testes: `javac --release 17 -Xlint:all` → **sucesso, sem avisos**.
- Projeto completo (`./gradlew build`): **não executado** (Forge inacessível neste ambiente).
- Verificação de sintaxe de todos os `.java` com `javac`: sem erros de sintaxe; os únicos erros restantes são símbolos do Minecraft/Forge/Brigadier ausentes do classpath, como esperado. Isso **não** prova que a camada Forge compila.

## 6. Resultado do GitHub Actions

**Não executado.** Para obter o resultado: envie o conteúdo do ZIP para a raiz de um repositório; o workflow roda `./gradlew coreTest` e depois `./gradlew build` e publica o JAR como artefato `ninjawars`. Se a compilação falhar, o erro mais provável é de assinatura de API do Minecraft na camada `mc`/`client` — enviar o log permite corrigir rapidamente.

## 7. Testes realizados

Executados aqui, com resultado real (`java -cp … AllTests`): `CoreTest` (original, 100% preservado) passou; `ExtraTest`: **125 verificações passaram**.

| Requisito da seção 6 | O que foi coberto |
|---|---|
| Duas vilas declarando guerra | Declaração, vila ocupada, trégua, intervalo após aliança, alvo derrotado ainda atacável. |
| Jogadores participando e saindo | Entrar/sair/voltar, dispensa (ban) e reconvocação pelo Kage, mudança de vila, quem saiu não pontua. |
| Pontuação por combate | Jogador (10), Kage (30), NPCs por classe, preparação, anti-farm (inclusive após reinício), teto de NPC, aliado/própria vila não contam. |
| Mobilização de NPCs | **Somente a contabilidade** (contagem, descontar morte uma vez, persistir, limpar no fim). Criação das entidades: pendente. |
| Vitória e derrota | Meta, tempo esgotado (mais pontos vence; empate), recompensas de vencedor/perdedor, mínimo de pontos, recompensa única, eventos após o fim ignorados. |
| Rendição | Atacante e defensor, registro e anúncio, vila de fora, rendição após o fim. |
| Alianças e tréguas | Proposta, recusa, expiração, proposta cruzada, aliança duplicada, rivalidade, apoio militar, fim da aliança retirando o apoiador, paz proposta/recusada/aceita, trégua dobrada e expirada. |
| Reinicialização / persistência | Ida e volta da serialização com guerra em andamento, recompensa pendente, anti-farm e mobilizados; formato 1 antigo; dado corrompido e versão futura rejeitados; save idempotente. *(A serialização, não o `SavedData` real do Forge.)* |
| Comandos de OP e Kage | **Não testado** (as regras de Kage no núcleo foram testadas; a verificação de permissão dos comandos exige o jogo). |
| Multiplayer | **Não testado.** |

## 8. Testes pendentes (precisam do jogo e do NarutoTo 0.4.1)

1. Compilar no GitHub Actions e abrir o JAR com o NarutoTo 0.4.1 num servidor dedicado e num cliente.
2. Conferir os advancements `narutoto:<vila>` e o comportamento ao trocar de vila (hipótese de M4).
3. Dois jogadores em vilas diferentes: `/kage nomear` (OP e Kage), declarar guerra, `/guerra participar`/`sair`, abates reais e placar.
4. `/guerra mobilizar`: criação dos ninjas, ataque apenas a inimigos inscritos, sumiço no fim, limite após reiniciar e após descarregar chunks.
5. Pagamento: confirmar `nnw_addNinjaExperience` e `nnw_addMoney`, inclusive jogador offline que entra depois.
6. `/stop` e reinício no meio de uma guerra: conferir `/kage info`, `/guerra status` e o painel.
7. Painel: tecla J (abrir/fechar), abas, rolagem, atualização automática, vários jogadores ao mesmo tempo, cliente sem o addon (deve ser recusado no login).
8. Idiomas pt-BR e en-US no jogo; resolução pequena de tela.
9. Compatibilidade com o Clan Expansion (Parte 7) e uso da API por ele.
10. Conflito de nomes de comando `/guerra` e `/vila` com outros mods instalados.

## 9. Instruções de integração futura

- Dependa apenas de `br.nwar.api.*`; não acesse `br.nwar.mc.*` (pacote interno) nem altere `Politics` diretamente. Chame a API no servidor, na thread principal.
- Para reagir a política (guerra declarada, aliança, Kage), ouça `NationNewsEvent` no `MinecraftForge.EVENT_BUS` (chaves `nwar.news.*`).
- Novas vilas: `Village.register(new Village(id, advancement, entidades))` durante a inicialização e adicione `nwar.village.<id>` nos idiomas; o resto (painel, comandos, IA) as reconhece.
- Formato de dados: ao mudar `Politics.save()`, aumente `FORMAT` e mantenha a leitura das versões anteriores (como foi feito com a v1).
- Protocolo de rede: ao mudar mensagens, aumente `Net.VERSION`.
- Esta parte não foi integrada às demais e não altera o NarutoTo nem a Parte 7.
