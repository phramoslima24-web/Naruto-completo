# Relatorio da revisao - Parte 2 (Mangekyou Sharingan)

Base: `narutoto-mangekyou-addon-main.zip` (addon 2.9.1). Alvo: Minecraft 1.20.1, Forge 47.2.0, Java 17, Narutoto >= 0.4.1, GeckoLib 4.4.9.
O codigo do NarutoTo nao foi alterado. Nenhum arquivo de Susanoo, Kamui/Obito, Edo Tensei ou Rinnegan foi alterado (so os ganchos de TempState/NoAI no `RinneAbilities`, ja da entrega anterior).

## 1. Patch x versao-base
- SHA-256 do ZIP-base usado = SHA-256 do ZIP enviado.
- `part2.patch` (1a entrega) aplicava limpo e reproduzia os .java/.json, mas **nao incluia os 11 `*_glow.png` nem o README**; sozinho era incompleto.
- `part2_final.patch` (esta entrega, `git diff --binary`): `git apply --check` OK sobre a base limpa e a arvore resultante e IDENTICA ao projeto do ZIP (`diff -r` sem diferencas).
- A pasta `modificados/` da 1a entrega tinha um README desatualizado; foi regenerada.

## 2. Revisao por item
| # | Item | Resultado |
|---|---|---|
| 2 | AbilityHandler / AbilityScheduler | 2 defeitos corrigidos (ver 3). Resto coerente |
| 3 | Amaterasu (BlackFire*, BURNING) | Coerente. Comportamentos mantidos: Shift+uso apaga TODOS os fogos pretos (todas as dimensoes carregadas); nao respeita areas protegidas (nao alterado) |
| 3 | Izanagi | Coerente (arma 5 min, anula a morte, teleporta ao corpo, cobra a visao; `/kill` passa por cima) |
| 3 | Izanami | 1 defeito de interacao corrigido (ver 3) |
| 4 | Ativacao/desativacao | `use()` agora ignora jogador morto/espectador; Tempo Parado encerra ao fechar o Mangekyou/trocar de dimensao; mensagens/efeitos so para estagios 2 e 3 |
| 5 | Cooldowns, chakra, requisitos | Cooldown e gravado so se a habilidade teve sucesso. Chakra: `Bridge` le/grava `chakra` (existe na base, padrao 2000); `chakra_cost` na base e so exibicao -> sem cobranca dupla. **Recargas agora sobrevivem a morte** (antes zeravam). Requisitos: Mangekyou aberto (estagio 2/3, ou 4 = Rinnegan do Narutoto, ou variavel ilegivel), olho certo sem cegueira, implante que concede a habilidade |
| 6 | Sincronizacao | `SyncImplantPacket` (TRACKING_ENTITY_AND_SELF + login/respawn/dimensao/StartTracking, StopTracking limpa); cliente limpa ao sair do mundo; `SelectEyePacket` registrado e validado no servidor; troca de olho limitada a 1 por 0,5 s |
| 7 | Efeitos, olhos, particulas | Brilho emissivo (`RenderType.eyes`), fade/flash, fallback de textura, particulas no servidor (`activationFx`). **Nao verificado visualmente no jogo** |
| 8 | Sharingan normal / transplante / Rinnegan | Estagio 1 nao libera jutsus nem desenha olhos do addon; transplante (`sharingan_transplant`) nao interfere (o addon nao le essa variavel); estagio 4 nao e tratado como "despertar" nem desenha olhos. Nenhum conflito encontrado por leitura de codigo |
| 9 | Traducoes e texturas | pt_br/en_us com as mesmas chaves; todas as texturas que o EyeLayer monta existem (inclusive `_glow`); modelos/blockstates resolvem. Chaves do Eterno-sem-cegueira removidas (orfas) |
| 10 | Duplicacoes | 12 classes registradas no barramento, nenhuma duplicada; nenhum `@EventBusSubscriber` paralelo; nenhum evento tratado duas vezes na mesma classe; 0 ids/registros duplicados |

## 3. Correcoes aplicadas nesta revisao
1. `AbilityHandler.tsukuyomi`: um 2o Tsukuyomi sobre o mesmo alvo substituia o registro com `disabledAi=false` e a IA nunca voltava -> agora herda o valor anterior.
2. `IzanamiHandler.cast`: mob com `NoAI` temporario (Tsukuyomi/casulo) ficava sem dono ao ser preso -> o Izanami assume a posse (e limpa o marcador).
3. `AbilityHandler.use`: sem execucao por jogador morto/espectador.
4. `Implants.onClone`: copia `mkaddon_cd_*`. **Mudanca de comportamento intencional** (anti-exploit); se nao desejada, remover o `for` em `onClone`.
5. Idioma: removidas `eternal_no_blind` e `eternal_sight_restored`.
(Entregas anteriores, mantidas: TempState/NoAI/NoGravity, TimeStop, sincronizacao, EyeLayer, seletor de olho, Eterno nao isenta mais a cegueira.)

## 4. Arquivos
Ver `LISTA_ARQUIVOS.txt` (34 itens: 19 criados incl. 5 em PART2 e 11 mascaras PNG, 15 modificados; nenhum removido em relacao a base).

## 5. Dependencias
Nenhuma nova. Forge 1.20.1-47.2.0, GeckoLib 4.4.9, Java 17 (ja no `build.gradle`). Narutoto e acessado por reflexao (`Bridge`), sem dependencia de compilacao.

## 6. Registros e IDs
- Itens/blocos/entidades: nenhum novo. Rede `narutoto_mangekyou:main` versao "3": 0 Sync, 1 Learn, 2 SusanooAction, 3 UseJutsu, 4 SelectEye.
- Configs: `effects.activationFx`, `effects.timeStopEndsOnEyeClose` (common); `eyes.eyeGlow` (client).
- NBT: `mkaddon_tmp_noai`, `mkaddon_tmp_nograv`, `mkaddon_switch_tick` (+ `mkaddon_cd_*`, ja existentes, agora preservados na morte).

## 7. Resultado do GitHub Actions
**NAO EXECUTADO.** Este ambiente nao tem Gradle, Forge, GeckoLib nem rede, e eu nao tenho acesso ao seu repositorio. O workflow `build-jar` (push em `main` ou execucao manual; Java 17, Gradle 8.1.1, `gradle build`) esta intacto e deve ser rodado por voce. Qualquer afirmacao de "compila" seria falsa.

## 8. Testes
Realizados (estaticos):
- `validate_part2.py`: 0 erros (JSON, idiomas, chaves usadas x existentes, texturas de olho/itens/blocos, registros e ids duplicados, pacotes de rede, handlers).
- `javac` do JDK 21 sem as bibliotecas: sem erro de sintaxe; comparacao de erros contra a base -> os erros novos sao apenas simbolos externos ausentes (Minecraft/Forge/joml), nenhum entre classes do addon.
- Aplicacao do patch final sobre a base limpa e comparacao da arvore.
- Pre-visualizacao das mascaras de brilho (imagem), com identidade dos olhos preservada.

NAO realizados (exigem Minecraft): compilacao Gradle, carregamento do mod, ativar/desativar Mangekyou, Izanagi/Izanami/Amaterasu/Tsukuyomi/Tempo Parado, brilho e fade dos olhos (inclusive com shaders), particulas, seletor de olho, reinicio do servidor com efeitos ativos, multiplayer, transplante/Rinnegan.

## 9. Integracao final
1. Aplicar `part2_final.patch` na base (`git apply`) ou copiar os arquivos da lista.
2. Arquivos compartilhados (merge manual se outra parte tambem os alterou): `MangekyouAddon.java` (+1 `register(TempState.class)`, +1 `registerConfig(CLIENT)`), `Net.java` (VERSION "3" e +1 pacote no fim: outras partes usem id >= 5 e subam a versao), `ClientEvents.java` (logout, reload listener, seletor de olho), `Implants.java`, `lang/*.json` (so +1 chave `implant...obito`; -2 chaves do Eterno).
3. Rodar `python3 PART2/validate_part2.py .` apos a integracao para pegar ids/chaves duplicados.

## 10. Fora do escopo (nao tocado)
- `NativeKamui` e `ObitoHandler` tem `@SubscribeEvent` e NAO estao registrados em `MangekyouAddon` (handlers inertes) - parte Kamui/Obito.
- Faltam traducoes de `kamui_*`, `mode_*`, `truth_seeking_balls` e mensagens `mode_*`/`balls_*` - parte Kamui/Obito.
- Codigo morto inerte: `EyeCost`, `EyeDrops`, pacote `mangekyouizanagi` (excluido do jar).
