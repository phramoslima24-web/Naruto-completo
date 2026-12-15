# NarutoTo - Parte 9: HUD, interface, efeitos e sons

Mod separado, **somente cliente** (`narutoto_ui`), Minecraft 1.20.1, Forge 47.2.0, Java 17.
Não altera nenhuma outra parte e não precisa estar no servidor. Tecla **O** abre o painel (a H já é do Mangekyou nas Partes 1, 2, 3, 5 e 6; pode ser trocada nos controles).

## Compilar
Workflow: Java 17, Gradle 8.8, `gradle --no-daemon clean build --stacktrace`; o jar sai em `build/libs/`.
Envie o conteúdo desta pasta para um repositório no GitHub; o workflow gera o jar em *Actions > Artifacts*.

## O que tem
- HUD única (vida, chakra, Dōjutsus, modos, Seis Caminhos, clã e missão), posição arrastável.
- Painel com status, olhos, clã e atalho para a tela de guerras/diplomacia da Parte 8.
- Partículas **padrão do Minecraft** (não há partículas personalizadas).
- Sons e ícones próprios (gerados por `tools/gerar_recursos.py`).
- Cada efeito pode ser desligado; intensidade, volume e modo desempenho.

## O que NÃO tem
- Modelos ou animações novos (os Susanoos continuam com os atuais).
- Vila e status de guerra na HUD: a Parte 8 não sincroniza isso sem abrir o painel dela.
- Efeitos para habilidades dos clãs: a Parte 7 não envia esse estado ao cliente.

Veja `RELATORIO.md` para correções, dependências, testes e integração.
- Telas novas de seleção de jutsu: as existentes continuam sendo usadas.

## Aviso para a união das 9 partes
A Parte 6 compila apenas `com/uchihaultimate`. Ela arquivou a "Base B" em `legacy_base_b/` de propósito
(ver `docs/BASE_B_LEGADO.md` dentro dela). Não presuma que ela contém o que as outras fizeram:
- Parte 1: `SusanooFx`, `SusanooParticles`, `SusanooParticlesClient` não estão na Parte 6.
- Parte 3: o Kamui novo (`com/kamuiprison`, com `kamui/*` e `fx/*`) não está na compilação da Parte 6.
- Parte 5: o pacote `com/edotensei/reanim` não está na Parte 6.

Partes 1, 3, 5 e 6 usam o mesmo modId `uchiha_ultimate`: os jars não podem ser instalados juntos,
é preciso unir o código.

## Integração
A leitura é por reflexão (`State.java`). Se a união renomear pacotes, os itens correspondentes
simplesmente somem da HUD; atualize os nomes em `State.java`, `Effects.java` e `HubScreen.java`.

## Teste no jogo
1. O abre o painel; mudar uma opção e reiniciar mantém o valor.
2. Ativar Sharingan, Sennin, Susanoo e uma técnica do Rinnegan: som e partículas.
3. Entrar em servidor dedicado sem este mod instalado no servidor.
