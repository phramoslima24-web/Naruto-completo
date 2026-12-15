package net.minecraft.network.chat;
public interface Component {
    static MutableComponent translatable(String k, Object... a) { return new MutableComponent(); }
    static MutableComponent literal(String s) { return new MutableComponent(); }
    static MutableComponent empty() { return new MutableComponent(); }
}
