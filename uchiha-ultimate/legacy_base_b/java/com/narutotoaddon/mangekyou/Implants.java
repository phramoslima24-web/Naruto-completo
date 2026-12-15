package com.narutotoaddon.mangekyou;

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
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;

/** Implante guardado no jogador + aprendizado dos jutsus no menu de dojutsu do Narutoto. */
public final class Implants {
    private Implants() {}

    private static final String TAG = "mkaddon_implant";
    private static final String TAG_STAGE = "mkaddon_last_stage";

    /** Lista (CSV) de TODOS os olhos implantados. Nunca e apagada por um novo implante. */
    private static final String TAG_EYES = "mkaddon_eyes";
    /** Marca que o primeiro despertar (sorteio) ja aconteceu. Nunca volta a false. */
    private static final String TAG_AWAKENED = "mkaddon_awakened";

    /** Olho ATIVO: define a aparencia, o Susanoo do personagem e a cegueira. */
    public static Implant get(Entity e) {
        return Implant.byId(e.getPersistentData().getString(TAG));
    }

    /** Todos os olhos implantados (migra saves antigos que so tinham o olho ativo). */
    public static List<Implant> eyes(Entity e) {
        var d = e.getPersistentData();
        List<Implant> list = EyeSet.parse(d.getString(TAG_EYES));
        Implant act = get(e);
        if (act != null && EyeSet.add(list, act)) d.putString(TAG_EYES, EyeSet.write(list)); // save antigo
        return list;
    }

    public static boolean has(Entity e, Implant i) {
        return eyes(e).contains(i);
    }

    /** O jogador tem algum olho implantado que concede este jutsu? (habilidades de todos os olhos valem juntas) */
    public static boolean owns(Entity e, Ability a) {
        if (EyeSet.KAMUI.contains(a)) return !eyes(e).isEmpty() && (eternal(e) || eyes(e).contains(Implant.OBITO));
        return EyeSet.allows(eyes(e), a);
    }

    public static boolean awakened(Entity e) {
        return e.getPersistentData().getBoolean(TAG_AWAKENED) || !eyes(e).isEmpty();
    }

    /** Jutsus de todos os olhos, sem duplicados. */
    public static List<Ability> abilities(Entity e) {
        List<Implant> owned = eyes(e);
        return EyeSet.abilities(owned, eternal(e) || owned.contains(Implant.OBITO));
    }

    private static void store(ServerPlayer p, List<Implant> eyes, Implant active) {
        var d = p.getPersistentData();
        d.putString(TAG_EYES, EyeSet.write(eyes));
        d.putString(TAG, active.id);
        d.putBoolean(TAG_AWAKENED, true);
    }

    /** Estagio do dojutsu no Narutoto: 1 = Sharingan, 2 = Mangekyou... (-1 se nao deu para ler). */
    public static double stage(Entity e) {
        return Bridge.getDouble(e, "if_sharigan", -1);
    }

    public static boolean mangekyouActive(Entity e) {
        double s = stage(e);
        return s < 0 || s >= 2;
    }

    /**
     * Mangekyou ETERNO: a forma 3 do Narutoto (ou olhos Eternos do addon "Extracao de Olhos"). O Eterno nao cega:
     * Izanagi e Izanami deixam de cobrar a visao e qualquer cegueira existente e curada.
     */
    public static boolean eternal(Entity e) {
        if (stage(e) >= 3) return true;
        var d = e.getPersistentData();
        if (!d.contains("edotensei_eyes", 10)) return false;
        var eyes = d.getCompound("edotensei_eyes");
        return "eternal".equals(eyes.getCompound("Left").getString("Type"))
                || "eternal".equals(eyes.getCompound("Right").getString("Type"));
    }

    static void msg(ServerPlayer p, String key, Object... args) {
        p.sendSystemMessage(Component.translatable("msg." + MangekyouAddon.MODID + "." + key, args));
    }

    public static void sync(ServerPlayer p) {
        Implant i = get(p);
        Net.CH.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p),
                new SyncImplantPacket(p.getUUID(), i == null ? "" : i.id, i == null ? 0 : blindMask(p),
                        i == null ? "" : blindOwnerId(p), i == null ? "" : EyeSet.write(eyes(p))));
    }

    private static void sound(ServerPlayer p, String modSound, SoundEvent fallback, float pitch) {
        SoundEvent s = ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation("narutoto", modSound));
        p.level().playSound(null, p.blockPosition(), s != null ? s : fallback, SoundSource.PLAYERS, 1.0F, pitch);
    }

    // ---------------------------------------------------------------- Cegueira
    private static final String TAG_BLIND_MASK = "mkaddon_blind_mask";
    /** Id do implante (Madara, Itachi ou Shisui) cujo Izanagi/Izanami causou a cegueira atual. */
    private static final String TAG_BLIND_OWNER = "mkaddon_blind_owner";

    /** Olhos cegos: bit 1 = esquerdo, bit 2 = direito. */
    public static int blindMask(Entity e) {
        return e.getPersistentData().getInt(TAG_BLIND_MASK) & 3;
    }

    /**
     * Quem "possui" a cegueira atual: so o Mangekyou desse personagem devolve a visao. Em saves antigos (sem o
     * dono gravado) vale o implante atual do jogador, ou o Itachi (unico que curava antes).
     */
    public static Implant blindOwner(Entity e) {
        if (blindMask(e) == 0) return null;
        Implant o = Implant.byId(e.getPersistentData().getString(TAG_BLIND_OWNER));
        if (o != null && o.canBlind()) return o;
        Implant cur = get(e);
        return cur != null && cur.canBlind() ? cur : Implant.ITACHI;
    }

    /** Id do dono da cegueira ("" se nao esta cego). Usado na sincronizacao com o cliente. */
    public static String blindOwnerId(Entity e) {
        Implant o = blindOwner(e);
        return o == null ? "" : o.id;
    }

    /** Cega o olho usado (Izanagi / Izanami). So o Mangekyou do MESMO personagem devolve a visao. */
    public static void blind(ServerPlayer p, int eyeBit) {
        if (eternal(p)) { // Mangekyou Eterno: sem cegueira
            p.displayClientMessage(Component.translatable("msg." + MangekyouAddon.MODID + ".eternal_no_blind"), true);
            return;
        }
        int mask = blindMask(p) | (eyeBit & 3);
        if (blindMask(p) == 0) {
            // primeira cegueira: grava de qual Mangekyou ela veio (enquanto cego nao da para trocar de implante)
            Implant cur = get(p);
            if (cur == null || !cur.canBlind()) {
                cur = null;
                for (Implant i : eyes(p)) if (i.canBlind()) { cur = i; break; }
            }
            if (cur != null) p.getPersistentData().putString(TAG_BLIND_OWNER, cur.id);
            else p.getPersistentData().remove(TAG_BLIND_OWNER);
        }
        p.getPersistentData().putInt(TAG_BLIND_MASK, mask);
        Implant owner = blindOwner(p);
        Component who = Component.translatable(owner.nameKey());
        msg(p, (eyeBit & 1) != 0 ? "blinded_left" : "blinded_right", who);
        if (mask == 3) msg(p, "both_blind_warn");
        sync(p);
    }

    private static void clearBlind(ServerPlayer p) {
        p.getPersistentData().remove(TAG_BLIND_MASK);
        p.getPersistentData().remove(TAG_BLIND_OWNER);
        p.removeEffect(MobEffects.BLINDNESS);
    }

    /**
     * Devolve a visao dos dois olhos (cura da cegueira do Izanagi/Izanami). Qualquer Sharingan serve: nao importa de
     * qual personagem veio a cegueira. Usado pelo transplante do Extracao de Olhos e pelos itens de implante.
     */
    public static void restoreSight(ServerPlayer p) {
        if (blindMask(p) == 0) return;
        clearBlind(p);
        sync(p);
        sound(p, "inject", SoundEvents.PLAYER_LEVELUP, 1.0F);
        msg(p, "sight_restored");
        grantBar(p);
    }

    /**
     * Implanta o olho. Se o jogador esta cego, QUALQUER Mangekyou implantado devolve a visao dos dois olhos (nao e
     * mais exigido o olho do personagem que causou a cegueira).
     * Retorna false se foi recusado (o item nao deve ser consumido).
     */
    public static boolean apply(ServerPlayer p, Implant implant) {
        List<Implant> eyes = new ArrayList<>(eyes(p));
        if (blindMask(p) != 0) {
            EyeSet.add(eyes, implant); // cura: o olho entra na lista se ainda nao estava
            store(p, eyes, implant);
            if (implant != Implant.RINNE) recordCentralCollection(p, implant.id);
            restoreSight(p);
            return true;
        }
        if (!EyeSet.add(eyes, implant)) {
            msg(p, "eye_already_owned", Component.translatable(implant.nameKey())); // sem duplicar; item nao e consumido
            return false;
        }
        store(p, eyes, implant); // o olho novo vira o ativo; os anteriores e seus jutsus continuam
        if (implant != Implant.RINNE) recordCentralCollection(p, implant.id);
        sync(p);
        sound(p, "inject", SoundEvents.PLAYER_LEVELUP, 1.0F);
        p.sendSystemMessage(Component.translatable("msg." + MangekyouAddon.MODID + ".implant_done"));
        grantBar(p);
        return true;
    }

    private static void recordCentralCollection(ServerPlayer player, String id) {
        com.edotensei.eyes.PlayerEyes state = com.edotensei.eyes.PlayerEyes.load(player);
        java.util.LinkedHashSet<String> collection = new java.util.LinkedHashSet<>();
        if (state.mangekyouCollection != null && !state.mangekyouCollection.isBlank())
            for (String value : state.mangekyouCollection.split(",")) if (!value.isBlank()) collection.add(value.trim());
        collection.add(id);
        state.mangekyouCollection = String.join(",", collection);
        java.util.LinkedHashSet<String> ever = new java.util.LinkedHashSet<>();
        if (state.everEyes != null && !state.everEyes.isBlank())
            for (String value : state.everEyes.split(",")) if (!value.isBlank()) ever.add(value.trim());
        ever.add(id);
        state.everEyes = String.join(",", ever);
        state.save(player);
    }

    /** Primeiro despertar do Mangekyou: sorteia Sasuke, Madara, Itachi ou Shisui (uma unica vez, salvo para sempre). */
    public static void awakenLottery(ServerPlayer p) {
        if (awakened(p)) return;
        Implant drawn = EyeSet.draw(new java.util.Random(p.getRandom().nextLong()));
        List<Implant> eyes = new ArrayList<>();
        EyeSet.add(eyes, drawn);
        store(p, eyes, drawn);
        recordCentralCollection(p, drawn.id);
        sync(p);
        sound(p, "inject", SoundEvents.PLAYER_LEVELUP, 1.0F);
        p.sendSystemMessage(Component.translatable("msg." + MangekyouAddon.MODID + ".awakened_random",
                Component.translatable(drawn.nameKey())));
        grantBar(p);
    }

    /** Define o olho ativo solicitado pelo pacote, validando se o jogador realmente o possui. */
    public static void setActive(ServerPlayer p, String implantId) {
        Implant requested = Implant.byId(implantId);
        List<Implant> owned = new ArrayList<>(eyes(p));
        if (requested == null || !owned.contains(requested)) return;
        store(p, owned, requested);
        sync(p);
    }

    /** Troca o olho ativo (aparencia/Susanoo) entre os ja implantados. Nao mexe em jutsus. */
    public static void cycleActive(ServerPlayer p) {
        List<Implant> eyes = eyes(p);
        if (eyes.size() < 2) {
            msg(p, "single_eye");
            return;
        }
        Implant cur = get(p);
        Implant next = eyes.get((Math.max(0, eyes.indexOf(cur)) + 1) % eyes.size());
        store(p, eyes, next);
        sync(p);
        p.displayClientMessage(Component.translatable("msg." + MangekyouAddon.MODID + ".active_eye",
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
        p.displayClientMessage(Component.translatable("msg." + MangekyouAddon.MODID + ".own_selected",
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
        p.sendSystemMessage(Component.translatable("msg." + MangekyouAddon.MODID + ".placed", Component.translatable(key), slot));
    }

    /** Avisa quando o Mangekyou e ativado com um implante. */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.side.isClient()) return;
        if (!(e.player instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        double st = stage(p);
        double last = p.getPersistentData().getDouble(TAG_STAGE);
        // 1o despertar: sorteio unico. DESLIGADO por padrao: os poderes vem so dos olhos extraidos (config awakenLottery)
        // (sorteio proprio removido: o sorteio unico dos 5 Mangekyous agora e do sistema central, em EyeManager)
        Implant imp = get(p);
        if (st >= 2 && !eyes(p).isEmpty() && p.tickCount % 40 == 0) grantBar(p); // jutsus de todos os olhos na barra
        if (imp != null && st >= 2 && last < 2) {
            p.sendSystemMessage(Component.translatable("msg." + MangekyouAddon.MODID + ".awakened",
                    Component.translatable(imp.nameKey())));
        }
        p.getPersistentData().putDouble(TAG_STAGE, st);
        // Mangekyou Eterno: acaba com a cegueira (a existente tambem)
        if (blindMask(p) != 0 && eternal(p)) {
            clearBlind(p);
            sync(p);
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
        if (sel != null && !sel.isNative() && Bridge.getDouble(p, "chakra_cost", -1) != sel.chakraCost) {
            Bridge.setDouble(p, "chakra_cost", sel.chakraCost);
            Bridge.sync(p);
        }
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking e) {
        if (e.getTarget() instanceof ServerPlayer target && e.getEntity() instanceof ServerPlayer viewer) {
            Implant i = get(target);
            if (i != null) {
                Net.CH.send(PacketDistributor.PLAYER.with(() -> viewer), new SyncImplantPacket(target.getUUID(), i.id, blindMask(target), blindOwnerId(target), EyeSet.write(eyes(target))));
            }
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) sync(p);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) sync(p);
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) sync(p);
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone e) {
        var from = e.getOriginal().getPersistentData();
        var to = e.getEntity().getPersistentData();
        String old = from.getString(TAG);
        if (!old.isEmpty()) to.putString(TAG, old);
        if (!from.getString(TAG_EYES).isEmpty()) to.putString(TAG_EYES, from.getString(TAG_EYES));
        if (from.getBoolean(TAG_AWAKENED)) to.putBoolean(TAG_AWAKENED, true);
        if (from.contains(TAG_SEL)) to.putInt(TAG_SEL, from.getInt(TAG_SEL));
        // a cegueira sobrevive a morte: so o Mangekyou do mesmo personagem devolve a visao
        if (from.getInt(TAG_BLIND_MASK) != 0) {
            to.putInt(TAG_BLIND_MASK, from.getInt(TAG_BLIND_MASK));
            String owner = from.getString(TAG_BLIND_OWNER);
            if (!owner.isEmpty()) to.putString(TAG_BLIND_OWNER, owner);
        }
    }
}
