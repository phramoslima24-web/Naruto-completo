# Integração de módulos — Uchiha Ultimate

O projeto reúne em um único JAR os módulos de Seis Caminhos, Kamui Prisão, Uchiha-Hyuga, Obito Mangekyou, Mangekyou, Extração de Olhos e Edo Tensei.

A unificação de identidade foi aplicada: `mods.toml` declara somente `uchiha_ultimate`; existe uma única classe `@Mod`; os módulos integrados são inicializados pela classe principal; e os namespaces de assets, data e registros foram migrados para `uchiha_ultimate`.

Rinne2 e Obito Powers Unlocked não foram copiados como módulos separados porque se sobrepõem a classes/funções já fornecidas pelas versões integradas.

**Atenção:** os IDs de registro antigos foram substituídos. Faça backup dos mundos anteriores; a migração automática de IDs antigos de itens/entidades ainda não foi implementada.
