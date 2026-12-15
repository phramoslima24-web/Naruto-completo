# Uchiha Ultimate — regras de progressão integradas

## Identidade do mod
- O `mods.toml` declara somente `uchiha_ultimate`.
- Existe somente uma classe anotada com `@Mod`: `UchihaUltimate`.
- Os módulos Edo Tensei, Mangekyou, Kamui Prison, Uchiha-Hyuga, Seis Caminhos e Obito são inicializados pelo construtor principal.
- Os namespaces de registros e recursos foram reunidos em `uchiha_ultimate`.
- As configurações comuns do Mangekyou e de servidor do Kamui Prison são registradas em tipos diferentes para evitar colisão de dois arquivos COMMON no mesmo mod.

## Sorteio e coleção
- O sorteio inicial considera Madara, Itachi, Shisui, Sasuke e Obito.
- Um novo sorteio após recuperar a visão com Sharingan comum não repete o resultado anterior.
- O resultado e a coleção são persistidos no NBT do jogador.
- Mangekyou implantados também entram na coleção permanente.
- Os implantes e poderes já coletados continuam registrados mesmo quando o olho é trocado.
- O comando `/dojutsus` mostra a coleção, o EMS e o Rinne Sharingan.

## EMS
- Se o resultado atual do sorteio foi Itachi, são necessários os dois olhos Mangekyou de Madara.
- Se o resultado foi qualquer outro, são necessários os dois olhos Mangekyou de Itachi.
- Depois de desbloqueado, o EMS é permanente e os Mangekyous instalados passam a usar a forma Eterna.

## Kamui
- Os mixins originais do Narutoto continuam sendo usados.
- O Kamui é liberado pelo sistema de mixin somente quando o estado persistente `eternalUnlocked` está ativo.
- O Kamui não depende mais de o dono do Mangekyou equipado ser Obito.

## Rinne Sharingan vermelho
- A coleção dos cinco Mangekyous libera o implante Rinne (`rinne`).
- O jogador recebe o item Rinne Sharingan ao desbloquear.
- O implante final ativa os poderes de Tsukuyomi Infinito, raízes da Shinju e Amenominaka já presentes no módulo Mangekyou.
- A camada dos olhos usa a textura vermelha do Rinne Sharingan quando esse implante é o ativo.

## Limitações de validação
- A integração foi validada estaticamente: `mods.toml` tem um único mod ID e os JSONs de recursos passam pelo parser.
- Não foi possível executar `gradle build` neste ambiente: não há `gradle` instalado, nem script `gradlew` no projeto. O workflow GitHub Actions está incluído para executar a compilação com Gradle 8.8 e Java 17.
- A troca dos namespaces de registro de vários addons para `uchiha_ultimate` altera os IDs salvos no mundo. Faça backup dos mundos antigos antes de testar; itens/entidades registrados pelos namespaces antigos podem exigir migração de save.
- A execução dentro do Minecraft ainda precisa ser testada, principalmente NPC Obito, eventos de cliente, mixins Kamui e a entrega do item Rinne Sharingan.
