# Auditoria de integração — Uchiha Ultimate

Data: 2026-12-11
Base-alvo: Minecraft 1.20.1 / Forge 47.4.10 / Java 17
Narutoto de referência: `narutoto-0_4_1-forge.jar`

## 1. Arquivos de origem encontrados

O pacote original `Pasta de addons manguekyou(1).zip` contém:

| Fonte | Java | Observação inicial |
|---|---:|---|
| Narutoto Mangekyou Addon 2.9.1 | 79 | Base ampla de Mangekyou, Izanagi/Izanami, Amaterasu, Susanoo e Kamui nativo |
| Rinne2 2.2.0 | 24 | Os 24 nomes de classe também existem no Mangekyou 2.9.1; não importar como mod separado |
| Extração de Olhos 1.4.0 | 43 | Contém as 22 classes do Edo Tensei 1.1.0 e adiciona o sistema de olhos/transplantes |
| Edo Tensei 1.1.0 | 22 | Classes-base repetidas na Extração de Olhos 1.4.0 |
| Obito Mangekyou | 12 | Complemento de Obito e mixins; precisa comparar com os recursos Kamui do Mangekyou |
| Obito Powers Unlocked | 6 | Outro conjunto de mixins; sobreposição funcional potencial com Obito Mangekyou |
| Kamui Novo Poder | 24 | Projeto separado; `mods.toml` ainda usa placeholders `${mod_id}` e `${mod_version}` |
| Seis Caminhos de Pain | 7 | Módulo separado `rinnegan_paths` |
| Uchiha Hyuga | 12 | Módulo separado; `mods.toml` também usa placeholders |
| Fontes Narutoto 0.4.1 | 2.574 | Referência de APIs, procedimentos, registros e compatibilidade |

## 2. Estado do projeto unificado anterior

O ZIP `uchiha-ultimate-corrigido(1).zip` contém 111 arquivos Java e 137 arquivos de recursos. Já reúne código de Extração de Olhos/Edo Tensei, Mangekyou e uma camada própria Uchiha Ultimate/Obito.

Arquivos de build existentes: `build.gradle`, `settings.gradle` e `.github/workflows/build.yml`. O projeto usa Java 17, Forge 1.20.1-47.4.10 e `compileOnly` para o JAR do Narutoto 0.4.1.

## 3. Integrações ainda não comprovadas no projeto unificado

- **Seis Caminhos de Pain:** o pacote-fonte tem 7 classes em `dev.rinneganpaths`; não foi encontrada essa package no código Java do projeto unificado.
- **Kamui Novo Poder / Prisão:** o pacote-fonte tem 24 classes em `com.kamuiprison`; essa package não foi encontrada no código Java unificado. Verificar se o JAR `kamuiprison` que o usuário usa é esse mesmo projeto e decidir a incorporação sem duplicar a dimensão/prisão.
- **Uchiha Hyuga:** 12 classes em `com.uchihahyuga.evolution`; não foram encontradas no código Java unificado.
- **Obito:** o projeto unificado já tem entidade, renderer e mixins próprios; comparar cuidadosamente com os dois projetos-fonte antes de migrar código para não duplicar handlers ou mixins.
- **Rinne2:** não deve ser adicionado como segundo mod. Seus 24 nomes de classe coincidem com os 24 nomes do pacote Mangekyou 2.9.1; diferenças de conteúdo precisam ser comparadas por hash/diff antes de descartar qualquer versão.

## 4. Erros conhecidos a corrigir antes do teste

- Um log de execução aponta `Registry Object not present: uchiha_ultimate:obito_npc` em `UuClient.onRenderers`. A versão-fonte atual já tenta consultar o registro pelo `ForgeRegistries` e ignora o renderer com mensagem de erro se a entidade não existir. É necessário recompilar exatamente esta fonte e confirmar que `UuRegistry.register(modEventBus)` foi executado no JAR instalado.
- Outro relatório aponta falha durante `ObitoNpcModel.getModelResource`/GeckoLib. Os caminhos `assets/narutoto/geo/npc.geo.json` e `assets/narutoto/animations/npc.animation.json` existem no JAR-base 0.4.1; ainda falta reproduzir o erro com o JAR atual e conferir a versão de GeckoLib usada em compilação e execução.
- O `mods.toml` atual declara três IDs (`uchiha_ultimate`, `edotensei` e `narutoto_mangekyou`). Isso gera um único arquivo JAR, mas ainda não é literalmente um único mod ID. A consolidação para um único ID deve ser feita com cuidado para não quebrar registros, assets, mixins e dados já salvos.

## 5. Sequência de integração segura

1. Corrigir e validar os registros do NPC Obito e seus recursos GeckoLib.
2. Comparar as classes de Rinne2 com Mangekyou 2.9.1 por conteúdo, não apenas pelo nome.
3. Migrar Seis Caminhos de Pain, Kamui Novo Poder/Prisão e Uchiha Hyuga, um módulo por vez.
4. Unificar IDs, registros, eventos, pacotes de rede e dependências em um único mod ID `uchiha_ultimate`, sem manter IDs antigos duplicados.
5. Integrar a progressão acordada: sorteio inicial de Mangekyou sem repetição imediata; histórico/coleção persistente; cegueira por olho e transplante de Sharingan normal; condição EMS especial (Itachi sorteado => dois olhos de Madara; demais sorteios => dois olhos de Itachi); Kamui disponível a qualquer EMS; Rinne Sharingan vermelho automático após obter todos os Mangekyous.
6. Compilar no GitHub Actions e testar em instância limpa com Narutoto 0.4.1 e dependências reais.

## 6. Limitações desta auditoria

Esta etapa é uma auditoria estática de arquivos e estrutura. Não foi executado `gradle build` nem teste dentro do Minecraft: o ambiente de trabalho não tem o comando `gradle` instalado. Nenhuma classe Java foi alterada nesta etapa.
