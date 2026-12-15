package com.narutotoaddon.clanexpansion.world;

import com.narutotoaddon.clanexpansion.clan.Clan;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.AABB;

/** Registro persistido de um bairro ja construido. */
public class DistrictRecord {
    public static final int SIZE = 30;

    public final Clan clan;
    public final int originX;
    public final int originZ;
    public final int groundY;

    public DistrictRecord(Clan clan, int originX, int originZ, int groundY) {
        this.clan = clan;
        this.originX = originX;
        this.originZ = originZ;
        this.groundY = groundY;
    }

    public BlockPos center() {
        return new BlockPos(originX + SIZE / 2, groundY + 1, originZ + SIZE / 2);
    }

    public AABB bounds() {
        return new AABB(originX - 2, groundY - 3, originZ - 2, originX + SIZE + 2, groundY + 16, originZ + SIZE + 2);
    }

    public BlockPos local(int lx, int ly, int lz) {
        return new BlockPos(originX + lx, groundY + ly, originZ + lz);
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("clan", clan.id);
        t.putInt("x", originX);
        t.putInt("z", originZ);
        t.putInt("y", groundY);
        return t;
    }

    public static DistrictRecord load(CompoundTag t) {
        Clan c = Clan.byId(t.getString("clan"));
        if (c == null) return null;
        return new DistrictRecord(c, t.getInt("x"), t.getInt("z"), t.getInt("y"));
    }
}
