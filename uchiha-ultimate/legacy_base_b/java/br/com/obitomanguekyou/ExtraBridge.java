package br.com.obitomanguekyou;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Ponte OPCIONAL com o addon Extracao de Olhos (mod id "uchiha_ultimate", pacote com.edotensei.eyes), sem dependencia de
 * compilacao. O olho do Obito e um olho Mangekyou ("mangekyo_eye") com dono "obito" (NBT Owner): o Extracao de
 * Olhos ja desenha a textura do Mangekyou do Obito, tem o texto "Obito Uchiha" e instala/retira o olho pela interface
 * dele. Este addon so acrescenta o que faltava: o item na aba criativa, o reconhecimento dos poderes do Obito e o
 * dono "obito" nos olhos do sorteio.
 */
public final class ExtraBridge {
    private ExtraBridge() {}

    public static final String EXTRA_MOD_ID = "uchiha_ultimate";
    private static final String EYES_TAG = "edotensei_eyes"; // dados persistentes do jogador (PlayerEyes.KEY)
    public static final String OBITO = "obito";

    public static boolean isLoaded() {
        try {
            return ModList.get() != null && ModList.get().isLoaded(EXTRA_MOD_ID);
        } catch (Throwable t) {
            return false;
        }
    }

    // ------------------------------------------------------------------ leitura (so NBT)

    private static boolean isObitoEye(CompoundTag eye) {
        String type = eye.getString("Type");
        return ("mangekyo".equals(type) || "eternal".equals(type)) && OBITO.equalsIgnoreCase(eye.getString("Owner"));
    }

    /** Algum dos dois olhos instalados e um Mangekyou do Obito? */
    public static boolean hasObitoEye(ServerPlayer p) {
        CompoundTag root = p.getPersistentData();
        if (!root.contains(EYES_TAG, 10)) return false;
        CompoundTag eyes = root.getCompound(EYES_TAG);
        return isObitoEye(eyes.getCompound("Left")) || isObitoEye(eyes.getCompound("Right"));
    }

    // ------------------------------------------------------------------ escrita (reflexao no EyeManager)

    /**
     * Sorteio venceu o Obito: os olhos Mangekyou/Eterno do jogador passam a ser do Obito (textura e dono). Usa o
     * proprio EyeManager.forceSet do Extracao de Olhos, que salva, sincroniza e reaplica as regras dele.
     */
    public static void applyObitoToEyes(ServerPlayer p) {
        if (!isLoaded()) return;
        try {
            CompoundTag root = p.getPersistentData();
            if (!root.contains(EYES_TAG, 10)) return;
            CompoundTag eyes = root.getCompound(EYES_TAG);

            Class<?> managerC = Class.forName("com.edotensei.eyes.EyeManager");
            Class<?> eyeC = Class.forName("com.edotensei.eyes.Eye");
            Class<?> typeC = Class.forName("com.edotensei.eyes.EyeType");
            Class<?> sideC = Class.forName("com.edotensei.eyes.EyeSide");
            Method typeById = typeC.getMethod("byId", String.class);
            Method sideById = sideC.getMethod("byId", String.class);
            Constructor<?> eyeCtor = eyeC.getConstructor(typeC, String.class);
            Method forceSet = managerC.getMethod("forceSet", ServerPlayer.class, sideC, eyeC);

            for (String[] side : new String[][] {{"left", "Left"}, {"right", "Right"}}) {
                CompoundTag eye = eyes.getCompound(side[1]);
                String type = eye.getString("Type");
                if (!"mangekyo".equals(type) && !"eternal".equals(type)) continue;
                Object newEye = eyeCtor.newInstance(typeById.invoke(null, type), OBITO);
                forceSet.invoke(null, p, sideById.invoke(null, side[0]), newEye);
            }
        } catch (Throwable t) {
            System.err.println("[obito_manguekyou] nao consegui trocar os olhos para o Obito: " + t);
        }
    }

    // ------------------------------------------------------------------ aba criativa

    /** Coloca o Mangekyou do Obito (mangekyo_eye com Owner=obito) na aba criativa do Extracao de Olhos. */
    public static void onCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (!event.getTabKey().location().equals(new ResourceLocation(EXTRA_MOD_ID, "main"))) return;
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(EXTRA_MOD_ID, "mangekyo_eye"));
        if (item == null || item == Items.AIR) return;
        ItemStack stack = new ItemStack(item);
        stack.getOrCreateTag().putString("Owner", OBITO);
        event.accept(stack);
    }
}
