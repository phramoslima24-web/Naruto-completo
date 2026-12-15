# Parte 4/9 — Rinnegan e Seis Caminhos de Pain (v1.0.1, revisada)

Addon independente (`narutoto_rinnegan`) para Narutoto 0.4.1 · Minecraft 1.20.1 · Forge 47.4.10 · Java 17 · GeckoLib 4.4.9.

## Estado da verificação (leia primeiro)
- **Compilação Gradle: NÃO realizada.** O ambiente de trabalho não tem Gradle, JDK 17, nem acesso ao Maven do Forge. Rodar o workflow `.github/workflows/build.yml` no GitHub é o primeiro passo obrigatório.
- Feita apenas verificação de **sintaxe** (parser do javac): 0 erros de sintaxe; os únicos erros restantes são "símbolo/pacote não encontrado" (esperado sem as classes do Minecraft/Forge/Narutoto).
- **Nenhum teste dentro do Minecraft foi feito.** Tudo abaixo em "Testes pendentes" precisa ser validado em jogo.
- Verificações estáticas feitas: todas as chaves de tradução usadas no código existem em pt_br e en_us; texturas referenciadas existem; sem registros do Forge (sem risco de ID duplicado).

## Revisão v1.0.1 (o que foi verificado e corrigido)
**Verificado contra o JAR real `narutoto-0_4_1-forge.jar` (javap/unzip), não contra suposição:**
- `PlayerVariables`: `chakra`, `chakra_maximum`, `ninja`, `if_sharigan`, `senin_mode`, `if_ninetails`, `team`, `syncPlayerVariables(Entity)` e `PLAYER_VARIABLES_CAPABILITY` existem com esses tipos → `ChakraBridge` usa membros reais.
- `ShinraTenseiJutsuProcedure.execute(LevelAccessor,double,double,double,Entity)`, `BanshoTeninJutsuProcedure.execute(mesma assinatura)`, `ChibakuTenseiJutsuProcedure.execute(LevelAccessor,Entity)`: assinaturas públicas conferem. O Narutoto as chama de `ReleaseJustuPProcedure` com os mesmos argumentos.
- `NarutotoModEntities.{PAIN_NPC,JIGOKUDO_NPC,KING_OF_HELL}`, `NarutotoModMobEffects.{GENJUTSU,GENJUTSU_2}`, `PainNPCEntity/JigokudoNPCEntity.setTexture(String)`, conquista `narutoto:learn_rinnegan`, sons `rinnegan_open`/`sharingan_end`/`pain_summon`, textura `rinnegan2.png`: existem.
- Todas as classes `net.mcreator.narutoto.*` importadas existem no JAR; nenhuma delas referencia photon/pehkui/playeranimator (o Narutoto declara esses mods como dependência de execução; o addon não precisa deles para compilar).
- Teclas nativas (códigos GLFW 67 88 90 86 66 265 78 341 75 262 263 264 46 345) × addon (U 85, R 82, G 71, Y 89): sem conflito.
**Diferenças de comportamento encontradas na leitura do código nativo:**
- Os jutsus do Deva nativos são disparados sem carga (accumulate_power = 0) quando chamados pelo addon, equivalente a um toque rápido da tecla Z; o Shinra Tensei com carga (≥2000 chakra) não é acionável pelo addon. Custo/recarga são do Narutoto (`shinra_tensei_cd`, `chibaku_tensei_cd`); o Banshō Ten'in nativo ignora quem está agachado → agora o addon avisa em vez de falhar em silêncio.
**Correções feitas nesta revisão:**
1. **Grave:** a validação periódica fechava qualquer Rinnegan sem conquista/flag em até 1 s — isso quebraria olhos transplantados por outro addon que definam `if_sharigan` direto. Agora só fecha se o Rinnegan foi aberto pelo addon (flag `opened`).
2. Uso das técnicas não exige mais `ninja>0` (os jutsus nativos só exigem Rinnegan aberto).
3. Login: zera indicadores/invocações órfãs após queda de servidor.
4. Clone do jogador: fora de morte (ex.: retorno do End) todos os dados do addon são mantidos; na morte só `eyes`.
5. Aviso para Banshō Ten'in agachado.
**Testes realizados (reais):** execução de `Scheduler` (ordem, atrasos, tolerância a exceção, `clear`), `Technique` (12 técnicas, índices = ordinal, chaves únicas, `byIndex` fora do intervalo) e contagem por caminho (3/1/2/1/2/3) em JVM 21; checagem de chaves de tradução (todas presentes em pt_br e en_us); checagem automática de classes/membros do Narutoto no JAR.
**Resultado do GitHub Actions:** **não existe** — o workflow nunca foi executado (sem acesso à rede/Maven neste ambiente). Compilação Forge continua NÃO verificada; o risco restante está nas APIs do Minecraft/Forge, que foram conferidas só por revisão manual.

## Arquitetura
O código-fonte `fontes_narutoto.zip` está em nomes SRG (decompilado do jar), então **não foi alterado**: tudo é addon, compilando contra `libs/narutoto-0_4_1-forge.jar` (compileOnly). Zero modificações em arquivos do Narutoto.

## Arquivos criados (todos novos)
Raiz: `build.gradle`, `settings.gradle`, `gradle.properties`, `.gitignore`, `gradle/wrapper/gradle-wrapper.properties`, `.github/workflows/build.yml`, `libs/narutoto-0_4_1-forge.jar` (cópia do jar da referência, só para compilar).
Recursos: `META-INF/mods.toml`, `pack.mcmeta`, `assets/narutoto_rinnegan/lang/{pt_br,en_us}.json`, `assets/narutoto/textures/entities/rpa_{asura,human,preta,naraka}.png` (copiadas das texturas do Uchiha-Ultimate).
Java (`br.com.narutoto.rinnegan`):
- `RinneganPathsMod`, `PathsConfig`
- `core/`: `PathId`, `Technique`, `ChakraBridge`, `PlayerData`, `Cooldowns`, `Scheduler`, `Targeting`, `Fx`, `Summons`, `DeathLedger`, `Msg`, `StateSync`, `RinneganService`, `Actions`
- `paths/`: `DevaPath`, `AsuraPath`, `HumanPath`, `AnimalPath`, `PretaPath`, `NarakaPath`, `BodiesPath`
- `events/ServerEvents`
- `network/Net`
- `client/ClientState`, `client/ClientSetup`
- `api/RinneganApi`

## Arquivos modificados
Nenhum arquivo do Narutoto ou de outras partes.

## Funcionalidades
**Rinnegan (`RinneganService`)** — servidor é a autoridade; estados `if_sharigan` (0/1/2/3/4) são exclusivos, só há transições 0/1/3→4 e 4→0.
- Tecla **U** abre/fecha. Requisitos: conquista `narutoto:learn_rinnegan` **ou** olhos Rinnegan marcados pela API (transplante), ou criativo; sem genjutsu/cegueira/modo senin/Ninetails total; Mangekyou precisa estar fechado.
- Funciona após transplante: o fluxo nativo (seta ↑) exige `!sharingan_transplant`; este não.
- Validação a cada 1 s: se o **próprio addon** abriu o Rinnegan e um requisito se perdeu → fecha. Rinnegan aberto pelo Narutoto ou por outro addon nunca é fechado por aqui. Fechar (por qualquer via, inclusive teclas nativas) desliga Gakidō e remove os corpos.
- Efeitos: visão noturna, som nativo `rinnegan_open`/`sharingan_end`, anéis de partículas. Aparência dos olhos: renderização nativa do Narutoto (`rinnegan2.png`), mantida.
**Seis Caminhos** (teclas: **G** próxima técnica, **Shift+G** anterior, **R** usar, **Y** corpos):
- Deva: Shinra Tensei, Banshō Ten'in, Chibaku Tensei — chamam diretamente os procedimentos nativos (custo/recarga/mensagens são do Narutoto).
- Asura: Rajada Mecânica (3 disparos, 450 chakra, 15 s).
- Humano: Extração de Alma (alcance 6, rouba chakra) e Leitura de Mente (extração de informações).
- Animal: 2 lobos + golem de ferro; um conjunto por dono; usar de novo dispensa.
- Preta: Gakidō (liga/desliga; absorve projéteis e dano de ataques em chakra) e Receptores de Chakra (prende até 3 alvos).
- Naraka: Rei do Inferno (entidade nativa; usa o mecanismo nativo `hell_tp`), Restauração, Rinne Tensei.
- **Seis corpos** (tecla Y): `PAIN_NPC`×5 + `JIGOKUDO_NPC`, texturas próprias; Y de novo com alvo sob a mira = comandar ataque; sem alvo (ou Shift+Y) = dispensar.
**Multiplayer/gerenciamento:** toda lógica no servidor; efeitos via `sendParticles/playSound`; HUD recebe `SyncPacket`; invocações registradas em `Summons` (tag `rpa_summon`, dono, tipo, expiração) → sem duplicação, expiram, somem com morte/logout/troca de dimensão, sem drops/XP, sem fogo amigo, órfãs são descartadas ao carregar.

## Registros e IDs
- Mod ID: `narutoto_rinnegan` · Canal: `narutoto_rinnegan:main` (v1; msgs 0 = ActionPacket, 1 = SyncPacket) · Config SERVER `narutoto_rinnegan-server.toml` · Overlay `narutoto_rinnegan_hud`.
- Teclas: `key.narutoto_rinnegan.{toggle=U,use=R,cycle=G,bodies=Y}` (sem conflito com as teclas do Narutoto C X Z V B N K . Ctrl ←↑→↓).
- SavedData: `narutoto_rinnegan_ledger`. Tags: `rpa_summon`; NBT: `rpa_owner/expire/kind/victim/defend/defend_until/hold_until`; `PersistentData.narutoto_rinnegan`.
- Nenhum item, bloco, entidade, som ou efeito novo registrado. Texturas em `narutoto:textures/entities/rpa_*.png` (prefixo único).
- **Ordem de `Technique` = protocolo de rede**; não reordenar sem subir a versão do canal.

## Dependências
Forge 47.x, Narutoto ≥0.4.1, GeckoLib ≥4.2 (compilado com 4.4.9, compileOnly). Nenhuma biblioteca adicional.

## Testes pendentes (todos, em jogo)
Compilação no Actions; carregar com Narutoto+GeckoLib; abrir/fechar Rinnegan (com conquista, com transplante, bloqueado por genjutsu); cada técnica; chamada direta dos 3 procedimentos nativos do Deva (animações/estado "using_shinra"); texturas dos corpos; Rei do Inferno (arrasto/dano nativo `hell_tp` e liberação); sincronia com 2+ jogadores; ausência de duplicatas ao repetir invocações; Rinne Tensei.

## Riscos conhecidos
1. Deva depende de comportamento nativo não testado fora do disparo por tecla Z.
2. Rei do Inferno: o dano/arrasto é do código nativo (13 por golpe via tick); a duração é limitada por `judgment_ticks` (padrão 40). Desligável na config.
3. Chikushōdō usa lobos/golem vanilla (a referência não traz criaturas próprias); corpo Animal usa a textura `pain` padrão (não há textura dedicada nos arquivos).
4. Corpos usam a IA do Narutoto; o Shinra Tensei de NPC deles pode empurrar o dono (o dano deles ao dono é cancelado, o empurrão não).
5. Reinício do servidor descarta invocações (por desenho).

## Integração final
1. Copiar o pacote `br.com.narutoto.rinnegan` e os recursos; manter o mod ID ou mesclar mudando `MODID`, o canal e o prefixo das chaves de lang.
2. Se for mesclado num único mod: mover `Net.register()` para o setup central e `PathsConfig.SPEC` para o registro de config.
3. Transplante de olhos: chamar `RinneganApi.setRinneganEyes(player, true/false)` ao implantar/remover olhos Rinnegan; ler estado com `RinneganApi.isRinneganActive`.
4. Edo Tensei/Obito/Mangekyou: usar `RinneganApi.deactivate`/`dismissAllSummons` ao reviver/trocar de olhos. Não há dependência das Partes 1–3.
