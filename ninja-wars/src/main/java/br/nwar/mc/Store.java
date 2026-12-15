package br.nwar.mc;

import br.nwar.core.Politics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

final class Store extends SavedData {
    final Politics politics;

    private Store(Politics politics) { this.politics = politics; }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putByteArray("data", politics.save());
        return tag;
    }

    static Store get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                tag -> new Store(Politics.load(tag.getByteArray("data"), ModConfigs.settings())),
                () -> new Store(new Politics(ModConfigs.settings())),
                "nwar_politics");
    }
}
