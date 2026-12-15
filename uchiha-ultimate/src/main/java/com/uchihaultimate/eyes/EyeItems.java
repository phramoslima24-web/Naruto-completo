package com.uchihaultimate.eyes;

import com.uchihaultimate.ModRegistry;
import javax.annotation.Nullable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.RegistryObject;

/** Conversao entre {@link Eye} e itens. */
public final class EyeItems {
    private EyeItems() {}

    /** Item de um olho. Mangekyou comum tem um item por dono; os demais usam NBT {@code Owner} quando ha dono. */
    public static RegistryObject<Item> registryFor(Eye eye) {
        switch (eye.type) {
            case BYAKUGAN:
                return ModRegistry.BYAKUGAN_EYE;
            case SHARINGAN:
                return ModRegistry.SHARINGAN_EYE;
            case MANGEKYO: {
                RegistryObject<Item> owned = ModRegistry.MANGEKYOU_EYES.get(eye.owner);
                return owned != null ? owned : ModRegistry.MANGEKYO_EYE;
            }
            case ETERNAL:
                return ModRegistry.ETERNAL_EYE;
            case RINNEGAN:
                return ModRegistry.RINNEGAN_EYE;
            default:
                return ModRegistry.HUMAN_EYE;
        }
    }

    /** Item correspondente a um olho (olho humano comum vira o item "human_eye"). */
    public static ItemStack create(Eye eye) {
        RegistryObject<Item> reg = registryFor(eye);
        ItemStack stack = new ItemStack(reg.get());
        boolean fixed = reg.get() instanceof EyeItem item && !item.fixedOwner.isEmpty();
        if (!eye.owner.isEmpty() && !fixed) stack.getOrCreateTag().putString(EyeItem.OWNER_TAG, eye.owner);
        String origin = EyeOrigin.clean(eye.origin);
        if (!origin.isEmpty()) stack.getOrCreateTag().putString(EyeItem.ORIGIN_TAG, origin);
        return stack;
    }

    /** Olho representado pelo item, ou null se o item nao for um olho. */
    @Nullable
    public static Eye describe(ItemStack stack) {
        if (stack.isEmpty()) return null;
        if (stack.getItem() instanceof EyeItem item) return new Eye(item.eyeType, item.ownerOf(stack), item.originOf(stack));
        return describeOriginal(stack);
    }

    /**
     * Olhos ORIGINAIS do NarutoTo (itens *_eyeball) tratados pelo MESMO sistema de transplante: o olho do Sharingan e
     * o do Byakugan. (O {@code itachi_eyeball} nao entra: ele e removido do jogo pelo addon e o olho do Itachi vem do
     * cadaver.) Sem o NarutoTo instalado a tabela simplesmente nao encontra nenhum item.
     */
    private static final java.util.Map<String, EyeType> ORIGINAL_EYEBALLS = java.util.Map.of(
            "sharingan_eyeball", EyeType.SHARINGAN,
            "byakugan_eyeball", EyeType.BYAKUGAN);

    @Nullable
    private static Eye describeOriginal(ItemStack stack) {
        net.minecraft.resources.ResourceLocation id = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id == null || !"narutoto".equals(id.getNamespace())) return null;
        EyeType type = ORIGINAL_EYEBALLS.get(id.getPath());
        return type == null ? null : Eye.of(type);
    }
}
