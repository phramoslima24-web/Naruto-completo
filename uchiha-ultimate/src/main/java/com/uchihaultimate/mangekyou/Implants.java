package com.uchihaultimate.mangekyou;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import com.uchihaultimate.core.EyeData;
import com.uchihaultimate.core.EyeRules;
import com.uchihaultimate.core.EyeService;
import com.uchihaultimate.core.EyeStore;
import com.uchihaultimate.eyes.EyeType;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

/** Implante guardado no jogador + aprendizado dos jutsus no menu de dojutsu do Narutoto. */
public final class Implants {
    private Implants() {}

    private static final String TAG_STAGE = "mkaddon_last_stage";

    /** Estado central (servidor). Para entidades que nao sao jogadores: sem olhos. */
    private static EyeData data(Entity e) {
        return e instanceof Player p && !p.level().isClientSide ? EyeStore.load(p) : new EyeData();
    }

    /** Olho ATIVO (define o Susanoo do personagem). Derivado dos olhos instalados; RINNE se liberado e sem Mangekyou. */
    public static Implant get(Entity e) {
        return Implant.byId(EyeRules.resolveActive(data(e)));
    }

    /** Todos os implantes/poderes vindos dos olhos INSTALADOS (+ Rinne Sharingan, permanente apos liberado). */
    public static List<Implant> eyes(Entity e) {
        return AbilityRules.implants(data(e).left, data(e).right, data(e).rinneUnlocked);
    }

    public static boolean has(Entity e, Implant i) {
        return eyes(e).contains(i);
    }

    /** Alguma habilidade vinda dos olhos? Cada olho vale pelo seu lado (Rewind = esquerdo, Time Stop = direito...). */
    public static boolean owns(Entity e, Ability a) {
        EyeData d = data(e);
        return AbilityRules.owns(d.left, d.right, d.rinneUnlocked, a);
    }

    /** A habilidade tem ao menos um olho de origem que AINDA enxerga? */
    public static boolean hasSeeingSource(Entity e, Ability a) {
        EyeData d = data(e);
        return AbilityRules.hasSeeingSource(d.left, d.right, d.rinneUnlocked, d.blindMask, a);
    }

    public static boolean awakened(Entity e) {
        return data(e).awakened;
    }

    /** Jutsus de todos os olhos, sem duplicados. */
    public static List<Ability> abilities(Entity e) {
        EyeData d = data(e);
        return AbilityRules.abilities(d.left, d.right, d.rinneUnlocked);
    }

    /** Estagio do dojutsu no Narutoto: 1 = Sharingan, 2 = Mangekyou... (-1 se nao deu para ler). */
    public static double stage(Entity e) {
        return Bridge.getDouble(e, "if_sharigan", -1);
    }

    public static boolean mangekyouActive(Entity e) {
        double s = stage(e);
        return s < 0 || s >= 2;
    }

    /** Mangekyou ETERNO: forma 3 do Narutoto ou olho Eterno instalado. O Eterno nao cega. */
    public static boolean eternal(Entity e) {
        if (stage(e) >= 3) return true;
        EyeData d = data(e);
        return d.left.type == EyeType.ETERNAL || d.right.type == EyeType.ETERNAL;
    }

    static void msg(ServerPlayer p, String key, Object... args) {
        p.sendSystemMessage(Component.translatable("msg." + MangekyouModule.MODID + "." + key, args));
    }

    public static void sync(ServerPlayer p) {
        EyeService.sync(p, EyeStore.load(p));
    }

    private static void sound(ServerPlayer p, String modSound, SoundEvent fallback, float pitch) {
        SoundEvent s = ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation("narutoto", modSound));
        p.level().playSound(null, p.blockPosition(), s != null ? s : fallback, SoundSource.PLAYERS, 1.0F, pitch);
    }

    // ---------------------------------------------------------------- Cegueira (estado no sistema central)
    /** Olhos cegos: bit 1 = esquerdo, bit 2 = direito. */
    public static int blindMask(Entity e) {
        return data(e).blindMask & 3;
    }

    /** Cega o olho usado (Izanagi / Izanami). Qualquer Sharingan instalado depois devolve a visao. */
    public static void blind(ServerPlayer p, int eyeBit) {
        EyeService.blind(p, eyeBit);
    }

    /** Troca o olho ativo (aparencia/Susanoo) entre os possuidos. Nao mexe em jutsus. */
    public static void cycleActive(ServerPlayer p) {
        List<Implant> eyes = eyes(p);
        if (eyes.size() < 2) {
            msg(p, "single_eye");
            return;
        }
        Implant cur = get(p);
        Implant next = eyes.get((Math.max(0, eyes.indexOf(cur)) + 1) % eyes.size());
        EyeService.setActive(p, next.id);
        p.displayClientMessage(Component.translatable("msg." + MangekyouModule.MODID + ".active_eye",
                Component.translatable(next.nameKey())), true);
    }

    // ------------------------------------------------- Barra original do Narutoto
    /** Slots 1..10 = barra normal; 11..15 = fileira extra (so aparece com extra_choose). 16..20 existem mas nao sao exibidos. */
    private static final int BAR_NORMAL = 10, BAR_EXTRA = 15, BAR_ALL = 20;

    /** Slot vazio do Narutoto: os slots 1..10 comecam com " " (espaco), os 11..20 com "" e o reset deixa "". */
    private static boolean blankSlot(String v) {
        if (v == null) return true;
        String t = v.trim();
        return t.isEmpty() || t.equals("\"\"");
    }

    private static boolean extraRowOn(ServerPlayer p) {
        return Bridge.getBool(p, "extra_choose", false);
    }

    /** Ultimo slot VISIVEL: 10 (barra normal) ou 15 (com a fileira extra ligada). */
    private static int visibleSlots(ServerPlayer p) {
        return extraRowOn(p) ? BAR_EXTRA : BAR_NORMAL;
    }

    /** Primeiro slot visivel vazio, ou -1 se a barra esta cheia. */
    private static int firstFreeSlot(ServerPlayer p) {
        int max = visibleSlots(p);
        for (int n = 1; n <= max; n++) {
            if (blankSlot(Bridge.getString(p, "jutsu_key" + n, ""))) return n;
        }
        return -1;
    }

    /** Grava o jutsu no slot do jeito do Narutoto: jutsu_keyN (o que a barra le) + dado persistente "jutsuN" (o que o Bind2 le). */
    private static boolean putInSlot(ServerPlayer p, int n, String name) {
        if (!Bridge.setString(p, "jutsu_key" + n, name)) return false;
        p.getPersistentData().putString("jutsu" + n, name);
        return true;
    }

    /** Tira o jutsu de qualquer outro slot (evita ele aparecer duas vezes na barra). */
    private static void clearElsewhere(ServerPlayer p, String name, int keep) {
        for (int n = 1; n <= BAR_ALL; n++) {
            if (n == keep) continue;
            if (name.equals(Bridge.getString(p, "jutsu_key" + n, "").trim())) {
                Bridge.setString(p, "jutsu_key" + n, n <= BAR_NORMAL ? " " : "");
                p.getPersistentData().remove("jutsu" + n);
            }
        }
    }

    /**
     * Coloca os jutsus de TODOS os olhos na barra original do Narutoto: grava o nome no learned_jutsu e no
     * primeiro slot VISIVEL livre (1..10, depois 11..15 se a fileira extra estiver ligada). So adiciona o que
     * ainda nao foi aprendido; nunca remove nada. Se a barra estiver cheia, o jutsu fica aprendido e pode ser
     * posto num slot pelo botao do menu de dojutsu. Jutsus que versoes antigas deixaram em slots escondidos
     * (16..20) sao trazidos para um slot visivel.
     */
    public static void grantBar(ServerPlayer p) {
        if (!mangekyouActive(p)) return;
        String learned = Bridge.getString(p, "learned_jutsu", null);
        if (learned == null) return; // variaveis do Narutoto indisponiveis
        boolean changed = false;
        List<Ability> mine = abilities(p);

        // 1) jutsus novos (so se autoPlaceBar = true; senao o jogador escolhe o slot no menu)
        for (Ability a : mine) {
            if (!MangekyouConfig.AUTO_PLACE_BAR.get()) break;
            if (a.isLearnedIn(learned)) continue;
            String name = a.jutsuName();
            if (!Bridge.setString(p, "learned_jutsu", learned + name)) break;
            learned = learned + name;
            int slot = firstFreeSlot(p);
            if (slot > 0) putInSlot(p, slot, name);
            changed = true;
        }

        // 2) migracao: jutsus do addon parados nos slots escondidos 16..20 (ou 11..15 com a fileira desligada)
        for (int n = visibleSlots(p) + 1; n <= BAR_ALL; n++) {
            String v = Bridge.getString(p, "jutsu_key" + n, "");
            if (blankSlot(v)) continue;
            Ability a = Ability.byJutsuKey(v.trim());
            if (a == null || !mine.contains(a)) continue;
            int slot = firstFreeSlot(p);
            if (slot < 0) break;
            putInSlot(p, slot, v.trim());
            Bridge.setString(p, "jutsu_key" + n, "");
            p.getPersistentData().remove("jutsu" + n);
            changed = true;
        }
        if (!changed) return;
        Bridge.sync(p);
        if (p.getServer() != null) {
            p.getServer().execute(() -> {
                Bridge.callProcedure("JutsuSwichNameDisplayProcedure", p);
                Bridge.sync(p);
            });
        }
        sound(p, "learn_jutsu", SoundEvents.PLAYER_LEVELUP, 1.2F);
    }

    private static final String TAG_SEL = "mkaddon_sel";

    /** Jutsu escolhido pela tecla propria "trocar". */
    public static Ability ownSelected(ServerPlayer p) {
        List<Ability> all = abilities(p);
        if (all.isEmpty()) return null;
        return all.get(Math.floorMod(p.getPersistentData().getInt(TAG_SEL), all.size()));
    }

    public static void cycle(ServerPlayer p) {
        if (p.isShiftKeyDown()) { // Shift + tecla "trocar": troca o olho ativo
            cycleActive(p);
            return;
        }
        List<Ability> all = abilities(p);
        if (all.isEmpty()) {
            msg(p, "no_implant");
            return;
        }
        int next = (p.getPersistentData().getInt(TAG_SEL) + 1) % all.size();
        p.getPersistentData().putInt(TAG_SEL, next);
        p.displayClientMessage(Component.translatable("msg." + MangekyouModule.MODID + ".own_selected",
                Component.translatable(all.get(next).jutsuKey())), true);
    }

    /** Tecla propria "usar": jutsu do addon selecionado no menu do Narutoto, senao o escolhido por "trocar". */
    public static void useOwn(ServerPlayer p) {
        if (eyes(p).isEmpty()) {
            msg(p, "no_implant");
            return;
        }
        Ability a = Ability.byJutsuKey(Bridge.getString(p, "jutsu_choosed_name", ""));
        if (a == null || !owns(p, a)) a = ownSelected(p);
        AbilityHandler.use(p, a);
    }

    /**
     * Botao do menu de dojutsu: aprende o jutsu e o coloca no SLOT SELECIONADO da barra do Narutoto
     * (jutsu_choosed), igual aos jutsus do proprio mod: grava "jutsuN" e chama o Bind2Procedure.
     */
    public static void learn(ServerPlayer p, String abilityId) {
        learn(p, abilityId, 0);
    }

    /** slot 1..15 = slot escolhido no menu (15 so vale com a fileira extra); 0 = o slot selecionado na barra. */
    public static void learn(ServerPlayer p, String abilityId, int chosenSlot) {
        Ability a = Ability.byId(abilityId);
        if (a == null || !owns(p, a)) {
            msg(p, "wrong_implant");
            return;
        }
        if (!mangekyouActive(p)) {
            msg(p, "need_mangekyou");
            return;
        }
        String key = a.jutsuKey();
        String name = a.jutsuName(); // o Narutoto grava o nome traduzido
        String learned = Bridge.getString(p, "learned_jutsu", "");
        int slot = chosenSlot;
        if (slot < 1 || slot > visibleSlots(p)) slot = (int) Math.round(Bridge.getDouble(p, "jutsu_choosed", 1));
        if (slot < 1 || slot > visibleSlots(p)) slot = Math.max(1, firstFreeSlot(p));
        if (name.equals(Bridge.getString(p, "jutsu_key" + slot, "").trim())) {
            msg(p, "already_learned"); // ja esta exatamente nesse slot
            return;
        }
        if (!a.isLearnedIn(learned) && !Bridge.setString(p, "learned_jutsu", learned + name)) {
            msg(p, "bridge_error");
            return;
        }
        clearElsewhere(p, name, slot);
        putInSlot(p, slot, name); // jutsu_keyN (o que a barra le) + "jutsuN" (o que o Bind2Procedure copia)
        Bridge.sync(p);
        if (p.getServer() != null) {
            p.getServer().execute(() -> {
                Bridge.callProcedure("JutsuSwichNameDisplayProcedure", p);
                Bridge.sync(p);
            });
        }
        sound(p, "learn_jutsu", SoundEvents.PLAYER_LEVELUP, 1.2F);
        p.sendSystemMessage(Component.translatable("msg." + MangekyouModule.MODID + ".placed", Component.translatable(key), slot));
    }

    /** Avisa quando o Mangekyou e ativado com um implante. */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.side.isClient()) return;
        if (!(e.player instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        double st = stage(p);
        double last = p.getPersistentData().getDouble(TAG_STAGE);
        Implant imp = get(p);
        if (st >= 2 && !eyes(p).isEmpty() && p.tickCount % 40 == 0) grantBar(p); // jutsus de todos os olhos na barra
        if (imp != null && st >= 2 && last < 2) {
            p.sendSystemMessage(Component.translatable("msg." + MangekyouModule.MODID + ".awakened",
                    Component.translatable(imp.nameKey())));
        }
        p.getPersistentData().putDouble(TAG_STAGE, st);
        // Mangekyou Eterno: acaba com a cegueira (a existente tambem)
        if (blindMask(p) != 0 && eternal(p)) {
            EyeData d = EyeStore.load(p);
            EyeRules.cureBlindness(d);
            p.removeEffect(MobEffects.BLINDNESS);
            EyeService.commit(p, d);
            msg(p, "eternal_sight_restored");
        }
        // cego dos dois olhos: tela toda preta (cegueira escondida) e criaturas em volta brilham em branco
        if (blindMask(p) == 3) {
            p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0, false, false, false));
            for (LivingEntity le : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(24.0D),
                    x -> x != p && x.isAlive())) {
                le.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, false, false, false));
            }
        }
        // custo de chakra do jutsu do addon selecionado (o Narutoto so conhece os custos dos jutsus dele)
        Ability sel = Ability.byJutsuKey(Bridge.getString(p, "jutsu_choosed_name", ""));
        if (sel != null && Bridge.getDouble(p, "chakra_cost", -1) != sel.chakraCost) {
            Bridge.setDouble(p, "chakra_cost", sel.chakraCost);
            Bridge.sync(p);
        }
    }
}
