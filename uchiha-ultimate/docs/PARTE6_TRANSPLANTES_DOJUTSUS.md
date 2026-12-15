# Parte 6/9 — Sistema de Transplantes e Evolução dos Dojutsus

Base usada: **Base A** (`com.uchihaultimate.core`). Nada da Base B está compilado neste projeto.

## 0. Estado de verificação (leia primeiro)
| Item | Resultado |
|---|---|
| Compilação Gradle / GitHub Actions | **NÃO executada** (sem rede/Forge neste ambiente). Pendente: rodar o workflow. |
| Sintaxe Java (parser do javac, 81 arquivos) | 0 erros |
| Resolução de símbolos do projeto (javac sem MC) | nenhum método/campo do projeto sem resolução; só faltam tipos do Minecraft/Forge, como esperado |
| Lógica pura (Eye, EyeOrigin, EyeData, EyeRules, EyeTransplants, EyeProgress) | **53 testes OK** (`tools/logic-tests`) |
| Teste dentro do Minecraft (rede, UI, render, persistência real) | **NÃO realizado** |
| IDs de registro duplicados | nenhum (conferido por script) |
| Modelos de item → texturas / texturas fixas do addon | todas existem (conferido por script) |
| Chaves de tradução usadas pelo código | todas presentes em pt_br e en_us (conferido por script; chaves dinâmicas por convenção) |

## 1. Problemas encontrados e resolvidos
1. **Dois `@Mod` com o mesmo id** e dois sistemas de olhos paralelos → Base B arquivada em `legacy_base_b/`; sobra um só.
2. **Canal de rede duplicado**: o módulo Hyuuga da Base B criava `uchiha_ultimate:main`, o mesmo canal do `UUNetwork` (crash ao usar). Arquivado.
3. **Dados órfãos** (`data/uchiha_ultimate`: biome modifiers de Hashirama/Obito NPC…, dimensão da prisão, receitas, tag `konoha_ninja`) apontavam para entidades/itens que a Base A não registra → arquivados.
4. **Traduções dos olhos estavam no namespace antigo** (`*.edotensei.*`): toda a interface/mensagens apareceriam como chave crua. Migradas para `uchiha_ultimate`; faltavam também `implant.uchiha_ultimate.obito`, `msg.uchiha_ultimate.*` e `gui.uchiha_ultimate.*` (barra de jutsus do Mangekyou, Parte 2: só chaves de idioma adicionadas, copiadas dos textos existentes).
5. `mangekyo_owner` nativo do Narutoto **não era limpo** quando o jogador ficava sem Mangekyou → poderes nativos de Sasuke/Obito podiam vazar. Corrigido em `EyeService.enforce`.
6. Cegueira (Izanagi/Izanami) **não era limpa por lado** ao substituir/retirar o olho cego com algo que não fosse Sharingan. Corrigido (`EyeRules.clearBlindSide`).
7. Requisito do **Mangekyou Eterno** estava diferente do acordado nos documentos do projeto (a Base A exigia sempre Itachi). Agora: dois Mangekyous do **Itachi** nos dois olhos; **se o primeiro despertar sorteou o Itachi, os do Madara** (`EyeRules.eternalOwner`, ponto único para reverter).
8. Estados oculares impossíveis (dono incompatível com o tipo, cegueira em olho vazio/comum/Byakugan, olho ativo inexistente, Mangekyou comum com Eterno liberado, sorteio com dono inválido) agora são **reparados** ao carregar/sincronizar e a cada normalização (`EyeRules.sanitize`, idempotente).
9. Drop duplicado do Byakugan: NPCs Hyuuga soltavam `byakugan_eyeball` **e** deixavam cadáver com olhos. O drop original é removido (mesmo tratamento já dado ao Sharingan); o olho vem do cadáver.

## 2. Funcionalidades implementadas
- **Origem dos olhos** (`Eye.origin`, `EyeOrigin`): `""` natural/desconhecida · `player:<uuid>:<nome>` · `npc:<entidade>`. Gravada no olho (EyeData), no item (NBT `Origin`, sanitizada na leitura), no tooltip, na UI, em `/olhos status` e na API (`EyeView.leftOrigin()/rightOrigin()`).
- **Transplante unificado e validado** (`EyeTransplants.check/apply/remove/preview`, lógica pura):
  recusa item que não é olho, dono incompatível com o tipo (NBT adulterada) e "mesmo olho" (tipo+dono+origem). Mistura de famílias (Sharingan+Byakugan, Mangekyou+Rinnegan…) é permitida, como no NarutoTo.
- **Instalação com procedimento** (40 ticks, animação/efeitos, lentidão): o item só é consumido ao final, **depois de reconferido** (mesmo olho na mão, regras ainda válidas). Cancela ao morrer/sair. Retirada (60 ticks) e instalação são mutuamente exclusivas. O olho antigo volta ao inventário **com origem** (do jogador, se não tinha).
- **Entre jogadores**: por item — o dono retira o próprio olho (P / SHIFT+P), entrega o item, o outro instala. Ninguém consegue tirar o olho de outro jogador sem ação do dono (decisão de design, evita grief). Não há transplante direto jogador→jogador.
- **Olhos originais do NarutoTo** (`sharingan_eyeball`, `byakugan_eyeball`) abrem a **mesma** interface (evento cancelado em prioridade máxima; código do NarutoTo intacto). Uchiha pode receber Byakugan e Hyuuga pode receber Sharingan.
- **Interface** (`EyeTransplantScreen`): olho segurado + origem, os dois olhos (tipo/dono/origem), **prévia por lado** (desperta Eterno / libera Rinne Sharingan / entra como Eterno / cura cegueira / reduz ou eleva nível / devolve olho), e **painel de evolução** com progresso e dica ao passar o mouse.
- **Feedback visual** (`EyeFeedbackPacket`): clarão colorido por tipo na instalação e banner grande nas evoluções (Mangekyou, Eterno, Rinnegan, Rinne Sharingan, visão restaurada); a animação de instalação tem a cor do olho que entra.
- **Comando** `/olhos evolucao [jogador]` (andamento) e `/olhos status` agora mostra a origem.
- **Persistência**: ver §8.

## 3. Transplantes suportados
Itens `human_eye`, `byakugan_eye`, `sharingan_eye`, `mangekyo_eye`, `mangekyou_{itachi,shisui,madara,sasuke,obito}`, `eternal_eye`, `rinnegan_eye` (dono `pain` permitido) e os originais `narutoto:sharingan_eyeball` / `narutoto:byakugan_eyeball`, em **qualquer lado**, substituindo qualquer olho. Fontes de cadáver: ver `EyeSources`.

## 4. Evoluções suportadas (e as que NÃO existem)
Sharingan → Mangekyou (despertar sorteado, permanente) → Eterno → Rinnegan (+ Rinne Sharingan). Todos os requisitos são os já existentes; **nenhuma evolução automática foi adicionada**:
- **Mangekyou**: caminho do NarutoTo; sorteio 20% cada, uma única vez.
- **Eterno**: dois Mangekyous do dono exigido (Itachi; Madara se o sorteio foi Itachi) nos dois olhos → todos os Mangekyous viram Eternos.
- **Rinnegan**: evolução dos Eternos pelo caminho do NarutoTo (células de Hashirama + vida baixa) **ou** transplante de um Rinnegan.
- **Rinne Sharingan**: cinco Mangekyous no histórico + Rinnegan (Byakugan não exigido).
- **Não implementado de propósito**: "Sharingan de três tomoe" (não existe no NarutoTo 0.4.1 nem nas referências) e qualquer evolução do Byakugan.

## 5. Registros e IDs
Sem registros novos. Itens: os 11 acima + `mangekyou_*`; entidade `corpse`; aba `main`; Mangekyou: `black_fire`, `izanagi_body`, `susanoo_*`, `susanoo_lance`, `susanoo_projectile`, `yata_mirror`. Canal `uchiha_ultimate:main`, **versão do protocolo "4"**, mensagens (ordem fixa): 0 EyesSync, 1 EyeProcedure (agora com `arg` e modos INSTALL_START=3/INSTALL_DONE=4), 2 RemoveEye, 3 InstallEye, 4 LearnJutsu, 5 SusanooAction, 6 UseJutsu, 7 **EyeFeedback (novo)**.

## 6. Arquivos
**Criados**: `eyes/EyeOrigin.java`, `core/EyeTransplants.java`, `core/EyeProgress.java`, `tools/logic-tests/*`, `docs/PARTE6_*.md`, `docs/BASE_B_LEGADO.md`, `README.md`.
**Modificados**: `eyes/Eye`, `eyes/EyeItem`, `eyes/EyeItems`, `core/EyeData` (v3), `core/EyeRules`, `core/EyeService`, `core/Owners` (`PAIN`), `network/UUNetwork`, `network/EyeProcedurePacket`, `event/EyeEvents`, `eyes/client/EyeClientHooks`, `eyes/client/EyeTransplantScreen`, `api/EyeView`, `lang/pt_br.json`, `lang/en_us.json`, `build.gradle` (sem Mixin), `mods.toml` (descrição), `.github/workflows/build.yml` (passo de testes).
**Movidos para `legacy_base_b/`**: todo o código/recursos/docs da Base B (ver `docs/BASE_B_LEGADO.md`).

## 7. Dependências
Nenhuma nova. Removido do build: Mixin (a Base A não usa mixins). Mantidos: Forge 47.4.10, GeckoLib 4.4.9, JAR do NarutoTo 0.4.1 (`compileOnly`).

## 8. Dados persistentes
- NBT do jogador `uchiha_ultimate_eyes` (`EyeData`, **VERSION 3**): olhos esquerdo/direito (`Type`, `Owner`, **`Origin`**), sorteio, Eterno/Rinne liberados, cegueira, olho ativo, histórico permanente, flags de concessões. Saves v2 carregam (origem vazia).
- Cópia explícita em `PlayerEvent.Clone` (morte e retorno do End); gravado em todo `save`.
- NBT de item: `Owner`, **`Origin`**.
- **Somente leitura (migração única)**: `edotensei_eyes`, `mkaddon_*`, e agora `uhe_data.transplanted` (Uchiha que transplantou Byakugan na Base B passa a ter Sharingan+Byakugan).

## 9. Testes
Realizados: ver §0 (lógica pura 53 casos: origem, NBT, validação, Eterno com as duas regras de dono, Rinne, cegueira por lado, remoção, sanitize idempotente, round-trip/migração v2, prévia sem mutar, progresso, sorteio uniforme).
**Pendentes (precisam de Minecraft)**: instalar/retirar com animação; transplante entre dois jogadores; morte+respawn; reinício do servidor; sincronização cliente/servidor; render dos olhos e clarões; interface; comandos; Byakugan ativo com um só olho; conferência do protocolo "4" cliente/servidor.

## 10. Integração final
1. Use este projeto como base; **não** copie `legacy_base_b/` para `src/`. Siga `docs/BASE_B_LEGADO.md` parte a parte.
2. Pontos compartilhados que as outras partes podem tocar: `UUNetwork.register()` (acrescente mensagens **no fim**), `ModRegistry`, lang JSON, `EyeSources.register(...)`.
3. Regras de olhos ficam em `core/` (puras). Outras partes devem consultar/alterar olhos via `EyeService`/`UchihaUltimateAPI`, nunca gravar NBT direto.
4. Rode `bash tools/logic-tests/run.sh` após qualquer mudança em `EyeRules`/`EyeTransplants`.
