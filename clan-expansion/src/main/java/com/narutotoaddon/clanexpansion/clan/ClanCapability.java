package com.narutotoaddon.clanexpansion.clan;

import com.narutotoaddon.clanexpansion.ClanExpansionMod;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/** Registro, anexo e copia (morte/clone) da capability de dados de cla. */
@Mod.EventBusSubscriber(modid = ClanExpansionMod.MODID)
public final class ClanCapability {
    public static final Capability<ClanPlayerData> CAP = CapabilityManager.get(new CapabilityToken<ClanPlayerData>() {});
    private static final ResourceLocation KEY = new ResourceLocation(ClanExpansionMod.MODID, "clan_data");

    private ClanCapability() {}

    /** Dados do jogador; para entidades sem capability devolve um objeto descartavel. */
    public static ClanPlayerData get(Player player) {
        ClanPlayerData d = player.getCapability(CAP).resolve().orElse(null);
        return d != null ? d : new ClanPlayerData();
    }

    @SubscribeEvent
    public static void attach(AttachCapabilitiesEvent<Entity> event) {
        if (event.getObject() instanceof Player) {
            event.addCapability(KEY, new Provider());
        }
    }

    @SubscribeEvent
    public static void clone(PlayerEvent.Clone event) {
        event.getOriginal().reviveCaps();
        try {
            ClanPlayerData from = event.getOriginal().getCapability(CAP).resolve().orElse(null);
            ClanPlayerData to = event.getEntity().getCapability(CAP).resolve().orElse(null);
            if (from != null && to != null) {
                to.load(from.save());
            }
        } finally {
            event.getOriginal().invalidateCaps();
        }
    }

    private static class Provider implements ICapabilitySerializable<CompoundTag> {
        private final ClanPlayerData data = new ClanPlayerData();
        private final LazyOptional<ClanPlayerData> optional = LazyOptional.of(() -> data);

        @Nonnull
        @Override
        public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
            return cap == CAP ? optional.cast() : LazyOptional.empty();
        }

        @Override
        public CompoundTag serializeNBT() {
            return data.save();
        }

        @Override
        public void deserializeNBT(CompoundTag nbt) {
            data.load(nbt);
        }
    }
}
