# NarutoTo: Guerras e Kages (Parte 8)

Addon para **NarutoTo 0.4.1**, Minecraft 1.20.1, Forge 47.2.0, Java 17. Precisa estar no servidor e nos clientes.
Não usa GeckoLib próprio, não altera o JAR original e compila sem ele.

## Compilar
Envie o conteúdo desta pasta para a raiz de um repositório no GitHub. A aba **Actions** gera o artefato `ninjawars`.
Localmente: `./gradlew build` (o JAR sai em `build/libs`).

## Como funciona
- **Vilas:** as cinco do NarutoTo (konoha, suna, kiri, kumo, iwa). A vila do jogador é o advancement `narutoto:<vila>`.
- **Kage:** um por vila. Um OP nomeia o primeiro; o Kage pode passar o cargo. Quem troca de vila perde o cargo.
- **Guerra:** preparação (2 min) e depois pontos. Vence quem chegar a 200 ou tiver mais pontos após 120 min. Uma guerra por vila.
- **Pontos:** jogador inimigo inscrito 10 (Kage 30), genin 2, chunin 4, jonin 7, ANBU 10.
- **Anti-abuso:** mesmo alvo só pontua a cada 5 min (isso sobrevive ao reinício do servidor); pontos com NPC têm teto por jogador; quem não tem vila ou não se inscreveu não conta; a recompensa é paga uma única vez por guerra e só a quem fez pelo menos `pontosMinimosRecompensa` pontos (padrão 10).
- **Consequências:** trégua (dobrada para a derrotada; aparece no painel), rivalidade automática e recompensas (experiência ninja e dinheiro do NarutoTo). Rendição é registrada e anunciada à parte da vitória.
- **NPCs:** ninjas não contratados das vilas atacam inimigos durante a guerra. `/guerra mobilizar` cria 1 jonin e 3 chunin ao redor do Kage; somem no fim da guerra. O limite de mobilizados por vila é salvo com o mundo (vale para chunks descarregados e após reiniciar).
- **Painel:** tecla **J** (reconfigurável; a mesma tecla fecha) ou `/vila painel`. Mostra o seu resumo (vila, cargo, situação na guerra) e quatro abas: Vilas (Kage, guerra/trégua, aliadas, rivais), Guerras (placar, tempo, inscritos, ranking), Relações e Histórico. Atualiza sozinho a cada 5 s, mantendo aba e rolagem.

## Comandos
| Comando | Quem |
|---|---|
| `/kage info` | todos |
| `/kage nomear <jogador>` | OP ou Kage da vila |
| `/kage remover <vila>` | OP |
| `/kage renunciar` | Kage |
| `/guerra declarar <vila>`, `apoiar <vila aliada>`, `acordo <vila>`, `aceitar [vila]`, `recusar [vila]`, `render`, `mobilizar` | Kage |
| `/guerra convocar <jogador>`, `dispensar <jogador>` | Kage |
| `/guerra participar`, `sair`, `status`, `historico [página]` | jogadores |
| `/guerra encerrar <id>` | OP |
| `/vila info`, `/vila painel` | todos |
| `/vila alianca propor|aceitar|recusar|encerrar <vila>` | Kage |
| `/vila rivalidade declarar|encerrar <vila>` | Kage |

## Configuração
`<mundo>/serverconfig/nwar-server.toml`: preparação, duração, trégua, meta, teto de NPC, mobilização, validade das propostas, intervalo após romper aliança, intervalo para o mesmo alvo, recompensa mínima, tamanho do histórico e a tabela de pontos (`[pontos]`). As mudanças valem ao recarregar o arquivo, sem reiniciar.
Os tempos contam apenas com o servidor ligado. Os dados ficam em `<mundo>/data/nwar_politics.dat` (formato 2; o formato 1 das versões anteriores continua sendo lido). Um arquivo ilegível interrompe o carregamento em vez de ser sobrescrito por um estado vazio.

## Integração com o Clan Expansion (Parte 7)
Este addon não cria clãs. Outro addon pode usar `br.nwar.api.NinjaWarsApi` (somente leitura, lado servidor: `villages`, `villageOf`, `kageOf`, `isKage`,
`areAllied`, `areRivals`, `alliesOf`, `rivalsOf`, `areAtWar`, `activeWar` → `WarInfo`, `isEnrolled`)
e ouvir `br.nwar.api.NationNewsEvent`. Novas vilas: `br.nwar.core.Village.register(...)` mais as traduções.

## Testes automáticos
`./gradlew coreTest` roda `CoreTest` (originais) e `ExtraTest` (regras, anti-abuso, persistência) sem precisar do Minecraft.

## Teste rápido
1. Duas contas em vilas diferentes. O OP usa `/kage nomear` em cada uma.
2. `/guerra declarar <vila>`, as duas usam `/guerra participar`.
3. Espere a preparação, abata o outro e veja `/guerra status`.
4. Reinicie o servidor e confira `/kage info` e `/guerra status`.
