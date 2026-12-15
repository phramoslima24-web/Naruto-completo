# Uchiha Ultimate (Base A) — Parte 6/9: Transplantes e Evolução dos Dojutsus

Addon para **Narutoto 0.4.1** · Minecraft 1.20.1 · Forge 47.x · Java 17 · GeckoLib 4.x.

Uma única classe `@Mod` (`com.uchihaultimate.UchihaUltimate`, id `uchiha_ultimate`), um único sistema de olhos
(`com.uchihaultimate.core`). A antiga Base B (br.com.*, com.edotensei.*, com.narutotoaddon.*, com.kamuiprison.*,
com.uchihahyuga.*, dev.rinneganpaths.*) foi **arquivada fora da compilação** em `legacy_base_b/`.

- Relatório completo da Parte 6: `docs/PARTE6_TRANSPLANTES_DOJUTSUS.md`
- Como a conta de integração final deve tratar a Base B: `docs/BASE_B_LEGADO.md`
- API para outros addons: `docs/API.md`
- Testes da lógica pura (sem Minecraft): `bash tools/logic-tests/run.sh`

## Compilar pelo GitHub Actions
Envie a pasta inteira (com `libs/narutoto-0_4_1-forge.jar` e `.github/workflows/build.yml`). O workflow roda os testes
da lógica pura e depois `gradle clean build` (Java 17, Gradle 8.8). O artefato `uchiha-ultimate` é o JAR.
