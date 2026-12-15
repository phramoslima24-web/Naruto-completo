# Uchiha Ultimate

Addon unificado para **Narutoto 0.4.1**, Minecraft 1.20.1, Forge 47.4.10 e Java 17.

Este projeto reúne em um único JAR o sistema de olhos/transplantes, Edo Tensei, Mangekyou, Susanoo, Kamui, Seis Caminhos de Pain, Kamui Prisão, Uchiha-Hyuga e Obito.

## Mod ID único

O `mods.toml` declara somente `uchiha_ultimate`. A classe `UchihaUltimate` é a única classe `@Mod` e inicializa os módulos integrados. Os registros e recursos foram migrados para o namespace `uchiha_ultimate`.

## Progressão

- Sorteio entre Madara, Itachi, Shisui, Sasuke e Obito.
- Ao recuperar a visão com Sharingan comum, o próximo sorteio não repete o Mangekyou anterior.
- Coleção permanente de Mangekyous e poderes; trocar os olhos não apaga os poderes já obtidos.
- EMS: se o sorteio foi Itachi, exige os dois olhos de Madara; para qualquer outro resultado, exige os dois olhos de Itachi.
- Kamui para todos os EMS, mantendo também o Kamui nativo de Obito.
- Os cinco Mangekyous coletados liberam o Rinne Sharingan vermelho, seu item e os poderes de Tsukuyomi Infinito, Shinju e Amenominaka.
- Use `/dojutsus` para consultar a coleção e os desbloqueios.

Os detalhes estão em `REGRAS_IMPLEMENTADAS.md`.

## Compilar pelo GitHub Actions

1. Envie toda a pasta para um repositório GitHub, incluindo `libs/narutoto-0_4_1-forge.jar` e `.github/workflows/build.yml`.
2. O workflow usa Java 17 e Gradle 8.8. Ele roda em push para `main`/`master` ou manualmente em **Actions → Build Uchiha Ultimate → Run workflow**.
3. Baixe o artefato `uchiha-ultimate` na execução concluída.

O JAR do Narutoto em `libs/` é usado apenas para compilar (`compileOnly`) e não é empacotado.

## Atenção antes de testar

- Remova da pasta `mods` os JARs antigos dos addons que agora estão integrados. Mantenha o Narutoto original e as dependências necessárias, como GeckoLib.
- Faça backup dos mundos antigos. A mudança dos namespaces de registro para `uchiha_ultimate` pode fazer itens ou entidades dos IDs antigos precisarem de migração.
- Esta versão ainda não foi compilada nem testada dentro do Minecraft. Neste ambiente não há Gradle instalado nem script `gradlew`; a compilação precisa ser confirmada pelo GitHub Actions.
