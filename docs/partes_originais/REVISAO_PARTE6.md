# Revisão da Parte 6 (Base A) — relatório

**Veredito: NÃO APROVADA.** Falta validar no Minecraft e o resultado do GitHub Actions. Passar nos testes de lógica não basta e não é apresentado como aprovação.

## 1. Estado de verificação
| Verificação | Resultado |
|---|---|
| Testes de lógica (`bash tools/logic-tests/run.sh`) | **70 OK, 0 falhas** — os 53 originais continuam passando + 17 de regressão novos |
| Parser do javac (81 arquivos) | 0 erros de sintaxe |
| Resolução de símbolos do projeto | nenhum método/campo definido no projeto ficou sem resolução; 0 erros de assinatura/tipo em chamadas entre classes do projeto. Os únicos erros restantes são tipos/membros do Minecraft/Forge ausentes neste ambiente |
| **Compilação Gradle / GitHub Actions** | **NÃO executada. Não tenho acesso ao GitHub nem a Forge/rede aqui; não há resultado de Actions para informar.** Ao enviar o ZIP, o workflow roda os testes de lógica e `gradle clean build`; o resultado precisa ser anexado por quem rodar |
| Comportamento real no Minecraft | **NÃO testado** (ver §5) |
| Restauração da Base B | nenhuma; `legacy_base_b/` continua fora de `src/` e `@Mod` único |

## 2. Auditoria dos caminhos que alteram os olhos
Todo caminho que muda `EyeData.left/right` foi levantado (`grep` de `.left =`, `.right =`, `.set(`):
| Caminho | Passa por | Resultado |
|---|---|---|
| Item → `InstallEyePacket` → `EyeService.install` → `completeInstall` | `EyeTransplants.check` (2×) → `apply` → `normalize` (sanitize, histórico, Eterno, Rinne) → save → `enforce` → `commit` | OK |
| `/olhos definir`, `UchihaUltimateAPI.setEye` → `forceSet` | `EyeTransplants.apply` → `normalize` → save → `enforce` → `commit` | OK (corrigido: ver B4) |
| Retirada própria → `completeRemoval` | `EyeTransplants.remove` → save → `enforce` → `commit` | OK |
| Extração de cadáver | gera item com origem; não altera `EyeData` | OK |
| `initialize`, `adoptOriginalTransplants`, `adoptNativeAwakening`, evoluções nativas em `enforce` | escrevem direto, mas sempre seguidas de `normalize` (dentro do mesmo `enforce`) + save + sync | OK (B1, B5) |
| Carga (`EyeStore.load` / `EyeData.fromTag` / sync no cliente) | `EyeRules.sanitize` | OK; o reparo é aplicado na leitura e persistido no próximo `save` |

## 3. Defeitos encontrados nesta revisão e corrigidos
- **B1** Evolução nativa (Sharingan→Mangekyou/Eterno pela tecla do NarutoTo e Eterno→Rinnegan nativo) **perdia a origem registrada** do olho. Agora `promoted(..., previous)` e a conversão para Rinnegan preservam a origem.
- **B2** `UchihaUltimateAPI.setEye` com id de tipo desconhecido (erro de digitação de outro addon) **virava olho comum e apagava o olho atual** (`EyeType.byId` devolve NORMAL). Agora id desconhecido não muda nada. Acrescentados (aditivos, API_VERSION mantida): `setEye(..., origin)` e `checkInstall(player, side, type, owner)` (retorna `ok|not_an_eye|invalid_owner|same_eye`).
- **B3** `EyeService.blind` gravava cegueira em olho que não é da família Sharingan; o `sanitize` a apagava depois, mas a mensagem "ficou cego" já tinha aparecido. Agora só cega olho Sharingan/Mangekyou/Eterno (mesmo critério do `sanitize`).
- **B4** `forceSet` (comando/API) curava a cegueira nos dados mas não removia o efeito, não avisava e não disparava evento. Agora faz o mesmo que a instalação normal (efeito, mensagem, feedback, `SightRestored`), e o feedback de Rinnegan.
- **B5** Evoluções/adoções nativas gravavam e sincronizavam sem avisar a API. Agora disparam `UchihaEyeEvent.Changed`.
- **B6** Tela de transplante ficava com botões desatualizados se a sincronização chegasse com ela aberta. Agora reconstrói os botões quando os olhos mudam.
- **B7** `uhe_data` (migração Hyuuga da Base B) não era copiado na morte de um jogador ainda não inicializado. Incluído na cópia legada de `EyeStore.copyOnClone`.

## 4. Estados inválidos × dados legítimos
`EyeRules.sanitize` só remove: dono incompatível com o tipo, cegueira em olho fora da família Sharingan, olho ativo inexistente, sorteio com dono inválido, Mangekyou comum com Eterno liberado (vira Eterno). **Nunca toca**: tipo do olho, origem, histórico/coleção, Eterno/Rinne liberados, olho ativo válido, cegueira real. Testes novos provam: estado legítimo completo → `sanitize` devolve `false` e a NBT fica idêntica; origem preservada em olho comum doado e em Rinnegan com dono inválido; coleção dos 5 Mangekyous sobrevive a retirar/trocar todos os olhos, libera o Rinne com um Rinnegan, persiste no round-trip e o Rinne continua após retirar o Rinnegan.

## 5. Itens da revisão
| # | Item | Situação |
|---|---|---|
| 1 | Transplante esquerdo/direito | Código e fluxo auditados; **falta teste no jogo** |
| 2 | Compatibilidade entre tipos | `EyeTransplants.check` + testes; mistura de famílias permitida (decisão de design) |
| 3 | Origem e histórico | Corrigido B1; histórico permanente testado |
| 4 | Evolução do Sharingan | Código do NarutoTo/addon não alterado; **falta teste no jogo** |
| 5 | Evolução do Mangekyou | Sorteio único e permanente (Parte 2); a Base B re-sorteava ao recuperar visão — **não alterado**, decisão do integrador |
| 6 | Mangekyou Eterno | Regra Itachi (ou Madara se o sorteio foi Itachi) testada; **confirmar que é a regra desejada** |
| 7 | Uchiha × Hyuuga | Byakugan em Uchiha e Sharingan em Hyuuga via sistema único; **falta teste no jogo** (conquistas do NarutoTo ao conceder/revogar) |
| 8 | Cegueira por olho | Bits por lado; corrigido B3; testada |
| 9 | Recuperação da visão | Qualquer Sharingan cura **toda** a cegueira (regra documentada); olho novo limpa o lado; **decisão**: se quiser cura só do lado instalado, é uma mudança de regra |
| 10 | Coleção permanente | Testada (§4) |
| 11 | Persistência morte/relogin | Dados no NBT persistente do jogador + `copyOnClone` (morte e End); **falta teste real** (morte, relogin, reinício do servidor) |
| 12 | Interface | Corrigido B6; **não renderizada/testada no cliente real** (APIs de GUI do 1.20.1 usadas por conferência, sem compilar) |
| 13 | Sincronização | `sync` (jogador + rastreadores) em todo `commit`/`enforce` com mudança; protocolo "4"; **falta teste cliente/servidor** |
| 14 | API | Corrigido B2; origem exposta em `EyeView`; **sem teste com módulo externo** |

## 6. Testes pendentes no Minecraft (roteiro mínimo)
1. Servidor dedicado + 2 clientes. Jogador A: P / SHIFT+P retira cada olho (60 ticks); confirmar item com tooltip de origem e órbita vazia nos dois lados.
2. A entrega o item a B; B abre a tela (botão direito), confere a prévia, instala nos dois lados; confirmar animação de 40 ticks, consumo só no final, devolução do olho antigo com origem, e cancelamento ao trocar de item/morrer.
3. Mesmo olho no mesmo lado → recusa; item com `Owner` adulterado → recusa.
4. Eterno: dois Mangekyous do Itachi (ou do Madara se o sorteio foi Itachi) → desbloqueio, clarão/banner, todos viram Eternos; um olho só → nada.
5. Izanagi cega um olho; instalar Byakugan nesse lado (limpa só o lado) e depois Sharingan (cura tudo, mensagem, efeito removido).
6. Rinnegan: instalar `rinnegan_eye`; coleção dos 5 Mangekyous → Rinne Sharingan.
7. Uchiha com Byakugan e Hyuuga com Sharingan (conquistas/poderes do NarutoTo coerentes; retirar o olho desliga o poder).
8. `sharingan_eyeball`/`byakugan_eyeball` originais abrem a mesma tela; cadáver Hyuuga não solta mais `byakugan_eyeball`.
9. Morrer e respawnar; relogar; reiniciar o servidor: olhos, origem, coleção, Eterno/Rinne, cegueira iguais.
10. Vista de terceiros (StartTracking): o outro jogador enxerga as texturas corretas; troca de dimensão.
11. Teste de API: um addon externo chama `setEye` com tipo inválido (nada muda) e escuta `Changed`/`SightRestored`.
12. Rodar o workflow e anexar o log; ver o log do jogo por erros de recurso/tradução ausente.

## 7. Arquivos modificados nesta revisão
`core/EyeService.java`, `core/EyeStore.java`, `api/UchihaUltimateAPI.java`, `eyes/client/EyeTransplantScreen.java`, `tools/logic-tests/RulesTest.java`, `tools/logic-tests/stubs/**` (`toString` dos stubs de NBT), `docs/REVISAO_PARTE6.md`. (As mudanças da entrega anterior estão em `docs/PARTE6_TRANSPLANTES_DOJUTSUS.md`.)

## 8. Dependências
Nenhuma nova. Sem Mixin (a Base A não usa). Forge 47.4.10, GeckoLib 4.4.9, JAR do NarutoTo 0.4.1 (`compileOnly`), Java 17.
