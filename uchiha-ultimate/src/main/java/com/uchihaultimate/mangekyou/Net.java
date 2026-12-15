package com.uchihaultimate.mangekyou;

import com.uchihaultimate.network.UUNetwork;
import net.minecraftforge.network.simple.SimpleChannel;

/** Atalho para o canal unico do addon (os pacotes do Mangekyou sao registrados em {@link UUNetwork#register()}). */
public final class Net {
    public static final SimpleChannel CH = UUNetwork.CH;

    private Net() {}
}
