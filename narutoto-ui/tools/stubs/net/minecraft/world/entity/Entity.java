package net.minecraft.world.entity;
public class Entity {
    public java.util.UUID getUUID() { return java.util.UUID.randomUUID(); }
    public <T> net.minecraftforge.common.util.LazyOptional<T> getCapability(net.minecraftforge.common.capabilities.Capability<T> c) { return null; }
}
