# Uchiha Ultimate — validação funcional pendente

Este documento reúne os cenários solicitados para a primeira execução dentro do Minecraft. A existência de classes, registros ou mixins não comprova que o comportamento está correto no jogo.

## Itens a validar
- **Kamui para EMS:** testar as quatro rotas/mixins (intangibilidade, transferência, transferência 2 e clique) com EMS obtido por origens diferentes.
- **Rinne Sharingan:** conferir o item e a textura vermelha em jogo; confirmar que as técnicas ficam bloqueadas antes do desbloqueio e liberadas depois.
- **`/dojutsus`:** coletar habilidades de vários olhos, trocar o olho ativo e confirmar que a coleção não é perdida nem desabilitada. Repetir após relogin e morte.
- **Susanoo:** testar Madara, Itachi e Shisui em todos os estágios, com modelos, cores, ataques e troca de olho.
- **NPC Obito:** testar ovo de invocação, registro, modelo/animações, barra de chefe/vida, IA e persistência.
- **Novo sorteio:** recuperar a visão instalando Sharingan comum. O estado do sorteio deve ser reiniciado e o próximo Mangekyou não pode repetir o resultado anterior.
- **Transplantes:** conferir ambos os olhos, origem, tipo, visão, nível de evolução e histórico/coleção na interface.

## Observação técnica
O fluxo de recuperação e novo sorteio está em `MangekyouBridge.onInstalled`: o reset só ocorre quando o olho recebido é `EyeType.SHARINGAN` e o jogador está cego. O teste deve confirmar que todos os caminhos de transplante chegam a esse método.

A interface foi ampliada em `EyeTransplantScreen` para mostrar os metadados disponíveis em `PlayerEyes`/`Eye`. A origem é exibida a partir de `Eye.owner`; o histórico e a coleção são exibidos a partir de `everEyes` e `mangekyouCollection`.

## Critério de aceite
Só marcar cada item como concluído após teste em mundo de desenvolvimento com o mod Narutoto e as dependências compatíveis. Fazer backup do mundo antes do primeiro teste, pois os IDs de registro já foram unificados e a migração automática de saves antigos não está implementada.
