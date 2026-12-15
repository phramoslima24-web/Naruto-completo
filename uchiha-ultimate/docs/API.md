# API do Uchiha Ultimate (para Obito Ultimate, Amaterasu Ultimate, Narutoto Ultimate)

Contrato estável: **apenas** `com.uchihaultimate.api.*` (`UchihaUltimateAPI`, `EyeView`, `api.event.UchihaEyeEvent`). Só Strings, ints e booleans.
`API_VERSION = 1`. A dependência é sempre **addon → Uchiha Ultimate**; o Uchiha Ultimate nunca importa um addon (sem ciclos).

## Dependência
`mods.toml` do addon:
```toml
[[dependencies.meu_addon]]
    modId="uchiha_ultimate"
    mandatory=true
    versionRange="[1.0.0,)"
    ordering="AFTER"
    side="BOTH"
```
Compilação: coloque o jar do Uchiha Ultimate como `compileOnly fg.deobf(files('libs/uchiha-ultimate-1.0.0.jar'))` (ou um maven próprio) — no GitHub Actions publique o jar como release/artefato e baixe-o no workflow antes do build.

## Consultas
```java
EyeView v = UchihaUltimateAPI.getEyes(player);   // servidor: persistente; cliente: cópia sincronizada
v.leftType(); v.leftOwner(); v.rightType(); v.rightOwner();   // "mangekyo"/"eternal"/"rinnegan"..., "itachi"/"obito"...
v.hasMangekyou("obito");       // algum olho INSTALADO é Mangekyou (ou Eterno) do Obito
v.hasEternalEye();             // olho Eterno instalado
v.isEternalUnlocked();         // Eterno desbloqueado (permanente)
v.hasRinnegan();               // Rinnegan instalado
v.isRinneSharinganUnlocked();  // Rinne Sharingan liberado (permanente)
v.isMangekyouAwakened(); v.awakeningResult();   // primeiro sorteio e seu resultado permanente
v.hasMixedMangekyou();         // dois Mangekyous diferentes
v.isBlind(EyeView.LEFT);       // cegueira por olho
v.history(); v.everHadMangekyou("madara"); v.everHad("rinnegan");   // histórico permanente
v.activeEye();                 // olho ativo (define o Susanoo)
```
Chaves do histórico: `sharingan`, `byakugan`, `rinnegan`, `mangekyou:<dono>` (`madara|itachi|shisui|sasuke|obito`).

## Eventos (MinecraftForge.EVENT_BUS, só servidor, não cancelável)
`UchihaEyeEvent.Changed`, `MangekyouAwakened(owner)`, `EternalUnlocked`, `RinneSharinganUnlocked`, `SightRestored`.
```java
@SubscribeEvent public static void onRinne(UchihaEyeEvent.RinneSharinganUnlocked e) { ... e.getPlayer() ... e.getView() ... }
```

## Escrita (servidor)
- `UchihaUltimateAPI.registerEyeSource(entityId, tipo, dono, esq, dir)` — cadáver extraível (ex.: o NPC do Obito Ultimate com `"mangekyo","obito"`). Chamar no `FMLCommonSetupEvent`.
- `UchihaUltimateAPI.setEye(player, lado, tipo, dono)` — define um olho passando por todas as regras (histórico, Eterno, Rinne).

## Como cada projeto usa
- **Obito Ultimate:** `hasMangekyou(p,"obito")` para liberar Kamui/modos; `registerEyeSource` para o cadáver do NPC; `isEternalUnlocked`/`hasRinnegan` para a transformação.
- **Amaterasu Ultimate:** `hasAnyMangekyou()` + `v.hasMangekyou("itachi"/"sasuke"/"shisui")`; escutar `Changed` para ligar/desligar poderes.
- **Narutoto Ultimate:** consome tudo acima; as chaves NBT internas (`uchiha_ultimate_eyes`) **não** são contrato.

## Origem dos olhos (Parte 6)
`EyeView.leftOrigin()`, `EyeView.rightOrigin()` e `EyeView.origin(side)` retornam a origem registrada do olho:
`""` (natural/desconhecida), `player:<uuid>:<nome>` ou `npc:<entidade>` (ver `com.uchihaultimate.eyes.EyeOrigin`).
O item guarda a mesma string na NBT `Origin`. A origem é informativa e não participa de `Eye.equals`.
