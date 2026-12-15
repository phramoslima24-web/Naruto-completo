package com.uchihaultimate.eyes;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

/**
 * Olho extraido (Byakugan, Sharingan, Mangekyou de um dono, Eterno, Rinnegan) ou olho humano comum.
 * Botao direito abre a interface de transplante. Os Mangekyous tem um item por dono ({@code fixedOwner});
 * os demais (Eterno, Rinnegan do Pain...) guardam o dono na NBT {@code Owner}.
 */
public class EyeItem extends Item {
    public static final String OWNER_TAG = "Owner";
    /** NBT do item: origem do olho (ver {@link EyeOrigin}). Sempre sanitizada na leitura. */
    public static final String ORIGIN_TAG = "Origin";

    public final EyeType eyeType;
    /** Dono fixo (itens mangekyou_<dono>); vazio = o dono vem da NBT. */
    public final String fixedOwner;

    public EyeItem(EyeType eyeType) {
        this(eyeType, "");
    }

    public EyeItem(EyeType eyeType, String fixedOwner) {
        super(new Item.Properties().stacksTo(16).rarity(eyeType.level >= 2 ? Rarity.EPIC : Rarity.COMMON));
        this.eyeType = eyeType;
        this.fixedOwner = fixedOwner == null ? "" : fixedOwner;
    }

    /** Dono do olho representado pela pilha. */
    public String ownerOf(ItemStack stack) {
        if (!fixedOwner.isEmpty()) return fixedOwner;
        return stack.hasTag() ? stack.getTag().getString(OWNER_TAG) : "";
    }

    /** Origem registrada no item (jogador ou cadaver), ou "" se nao houver / estiver corrompida. */
    public String originOf(ItemStack stack) {
        return stack.hasTag() ? EyeOrigin.clean(stack.getTag().getString(ORIGIN_TAG)) : "";
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.uchihaultimate.eyes.client.EyeClientHooks.openTransplantScreen(hand));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return eyeType.level >= 3;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        String owner = ownerOf(stack);
        if (!owner.isEmpty()) {
            tooltip.add(Component.translatable("tooltip.uchiha_ultimate.eye_owner", Component.translatable("eye_owner.uchiha_ultimate." + owner)));
        }
        String origin = originOf(stack);
        if (!origin.isEmpty()) {
            tooltip.add(Component.translatable(EyeOrigin.isPlayer(origin) ? "tooltip.uchiha_ultimate.eye_origin_player"
                    : "tooltip.uchiha_ultimate.eye_origin_npc", EyeOrigin.displayName(origin)));
        }
        tooltip.add(Component.translatable("tooltip.uchiha_ultimate.eye_use"));
    }
}
