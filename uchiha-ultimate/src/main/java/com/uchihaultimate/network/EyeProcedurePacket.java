package com.uchihaultimate.network;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Servidor -> cliente: inicia/termina/cancela o efeito visual da retirada do proprio olho. */
public class EyeProcedurePacket {
    public static final int START = 0;
    public static final int DONE = 1;
    public static final int CANCEL = 2;
    /** Instalacao/substituicao de olho (arg = ordinal do EyeType que esta entrando). */
    public static final int INSTALL_START = 3;
    public static final int INSTALL_DONE = 4;

    private final int mode;
    private final int side;
    private final int duration;
    private final int arg;

    public EyeProcedurePacket(int mode, int side, int duration) {
        this(mode, side, duration, 0);
    }

    public EyeProcedurePacket(int mode, int side, int duration, int arg) {
        this.mode = mode;
        this.side = side;
        this.duration = duration;
        this.arg = arg;
    }

    public static void encode(EyeProcedurePacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.mode);
        buf.writeVarInt(msg.side);
        buf.writeVarInt(msg.duration);
        buf.writeVarInt(msg.arg);
    }

    public static EyeProcedurePacket decode(FriendlyByteBuf buf) {
        return new EyeProcedurePacket(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(EyeProcedurePacket msg, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.uchihaultimate.eyes.client.EyeClientHooks.procedure(msg.mode, msg.side, msg.duration, msg.arg)));
        context.setPacketHandled(true);
    }
}
