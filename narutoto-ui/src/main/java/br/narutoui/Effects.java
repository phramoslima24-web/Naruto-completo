package br.narutoui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import org.joml.Vector3f;
import java.util.List;

import java.util.HashSet;
import java.util.Set;

final class Effects {
    private static final Set<Integer> SUSANOOS = new HashSet<>();
    private static final Set<Integer> EDOS = new HashSet<>();
    private static final Set<Integer> DISSOLVING = new HashSet<>();
    private static String dimension = "";
    private static int ticks;
    /** Ticks sem efeitos apos entrar, renascer ou mudar de dimensao, enquanto os dados sincronizam. */
    private static int quiet;
    private static Object lastPlayer;

    static SoundEvent sound(String name) {
        return SoundEvent.createVariableRangeEvent(new ResourceLocation(NarutoUi.ID, name));
    }

    static void ui(String name) {
        if (Cfg.on("sons"))
            Minecraft.getInstance().getSoundManager()
                    .play(SimpleSoundInstance.forUI(sound(name), 1F, Cfg.VOLUME.get().floatValue()));
    }

    private static void at(Entity e, String name) {
        if (Cfg.on("sons"))
            ((ClientLevel) e.level()).playLocalSound(e.getX(), e.getY(), e.getZ(), sound(name), SoundSource.PLAYERS,
                    Cfg.VOLUME.get().floatValue(), 1F, false);
    }

    private static DustParticleOptions dust(int rgb) {
        return new DustParticleOptions(new Vector3f((rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F), 1F);
    }

    private static int amount(int base) {
        if (!Cfg.on("particulas")) return 0;
        double n = base * Cfg.INTENSITY.get() * (Cfg.on("desempenho") ? 0.35 : 1);
        return (int) Math.round(n);
    }

    /** Anel em volta da entidade; "height" e a altura a partir dos pes. */
    private static void ring(Entity e, ParticleOptions p, int base, double radius, double height) {
        int n = amount(base);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            e.level().addParticle(p, e.getX() + Math.cos(a) * radius, e.getY() + height, e.getZ() + Math.sin(a) * radius,
                    0, 0.03, 0);
        }
    }

    private static void aura(Entity e, ParticleOptions p, int base) {
        for (int i = amount(base); i > 0; i--)
            e.level().addParticle(p, e.getRandomX(0.9), e.getRandomY(), e.getRandomZ(0.9), 0, 0.04, 0);
    }

    static void tick(LocalPlayer p, State old, State now) {
        ticks++;
        String dim = p.level().dimension().location().toString();
        boolean moved = !dimension.isEmpty() && !dim.equals(dimension);
        if (moved && Cfg.on("fxKamui") && (dim.contains("kamui") || dimension.contains("kamui"))) {
            at(p, "kamui");
            ring(p, ParticleTypes.PORTAL, 40, 1.2, 1.0);
        }
        if (moved || p != lastPlayer) {
            quiet = 40;
            SUSANOOS.clear();
            EDOS.clear();
            DISSOLVING.clear();
        }
        dimension = dim;
        lastPlayer = p;
        if (quiet > 0) quiet--;
        else if (old != null) play(p, Transitions.between(old, now), now);
        if (ticks % (Cfg.on("desempenho") ? 12 : 4) == 0) sustained(p, now);
    }

    private static void play(LocalPlayer p, List<Transitions.Event> events, State now) {
        double eyes = p.getEyeHeight();
        for (Transitions.Event event : events) {
            String toggle = switch (event.group) {
                case DOJUTSU -> "fxDojutsu";
                case MODOS -> "fxModos";
                case KAMUI -> "fxKamui";
                case CAMINHOS -> "fxCaminhos";
                case AVISO -> null;
            };
            if (toggle != null && !Cfg.on(toggle)) continue;
            switch (event) {
                case SHARINGAN_ON -> face(p, now.form >= Snapshot.MANGEKYOU, "dojutsu", dust(0xD01010), eyes);
                case BYAKUGAN_ON -> burst(p, "dojutsu", dust(0xE8E6F5), eyes);
                case RINNEGAN_ON -> burst(p, "dojutsu", dust(0x9060E0), eyes);
                case DOJUTSU_OFF -> face(p, true, "clique", ParticleTypes.SMOKE, eyes);
                case EYES_CHANGED -> burst(p, "notificacao", ParticleTypes.ENCHANT, eyes);
                case SENIN_ON -> burst(p, "modo", dust(0xFF9A2E), 0.2);
                case GATES_UP -> burst(p, "modo", dust(0x30D060), 0.2);
                case NINETAILS_ON -> burst(p, "modo", dust(0xFF6A00), 0.2);
                // sem particulas aqui: o SusanooManager ja as envia do servidor; o som toca quando a entidade aparece
                case SUSANOO_UP -> { }
                case MODE_OFF -> burst(p, "clique", ParticleTypes.SMOKE, 1.0);
                case KAMUI_ON -> burst(p, "kamui", ParticleTypes.REVERSE_PORTAL, 1.0);
                case KAMUI_OFF -> burst(p, "clique", ParticleTypes.PORTAL, 1.0);
                case TECHNIQUE_USED -> burst(p, "modo", dust(0x6A35B0), 1.0);
                case NOTICE -> ui("notificacao");
            }
        }
    }

    /** A Parte 2 (ActivationFx) ja desenha o anel do Mangekyou a partir do servidor: so o som, para nao duplicar. */
    private static void face(Entity e, boolean mangekyou, String soundName, ParticleOptions p, double height) {
        if (mangekyou && Reflect.type("com.narutotoaddon.mangekyou.ActivationFx") != null) at(e, soundName);
        else burst(e, soundName, p, height);
    }

    private static void burst(Entity e, String soundName, ParticleOptions p, double height) {
        at(e, soundName);
        ring(e, p, 24, 0.7, height);
    }

    private static void sustained(LocalPlayer p, State now) {
        ClientLevel level = (ClientLevel) p.level();
        if (Cfg.on("fxModos")) {
            if (now.senin > 0) aura(p, dust(0xFF9A2E), 2);
            if (now.gates > 0) aura(p, dust(0x30D060), (int) Math.min(8, now.gates));
        }
        Set<Integer> susanoos = new HashSet<>();
        Set<Integer> edos = new HashSet<>();
        Set<Integer> dissolving = new HashSet<>();
        for (Entity e : level.entitiesForRendering()) {
            boolean near = e.distanceToSqr(p) <= 48 * 48;
            // o registro nao depende da distancia: sair e voltar do alcance nao repete o som
            if (e.getClass().getSimpleName().equals("CharacterSusanoo")) {
                susanoos.add(e.getId());
                if (near && Cfg.on("fxSusanoo")) {
                    if (quiet == 0 && !SUSANOOS.contains(e.getId())) at(e, "susanoo");
                    // o proprio Susanoo em primeira pessoa nao recebe particulas, para nao tapar a visao
                    if (!(Minecraft.getInstance().options.getCameraType().isFirstPerson() && e.distanceToSqr(p) < 9))
                        aura(e, ParticleTypes.SOUL_FIRE_FLAME, 3);
                }
            }
            Object edo = Reflect.call("com.edotensei.reanim.ClientReanimationCache", null, "get",
                    new Class<?>[]{int.class}, e.getId());
            if (edo == null) continue;
            edos.add(e.getId());
            boolean fading = Reflect.call(null, edo, "dissolving", new Class<?>[0]) instanceof Boolean b && b;
            if (fading) dissolving.add(e.getId());
            if (!near || !Cfg.on("fxEdo")) continue;
            if (quiet == 0 && !EDOS.contains(e.getId())) at(e, "edo");
            if (fading && !DISSOLVING.contains(e.getId())) burst(e, "edo", ParticleTypes.CLOUD, 1.0);
            else aura(e, ParticleTypes.WHITE_ASH, 3);
        }
        replace(SUSANOOS, susanoos);
        replace(EDOS, edos);
        replace(DISSOLVING, dissolving);
    }

    private static void replace(Set<Integer> target, Set<Integer> source) {
        target.clear();
        target.addAll(source);
    }

    static void reset() {
        SUSANOOS.clear();
        EDOS.clear();
        DISSOLVING.clear();
        dimension = "";
        lastPlayer = null;
    }

    private Effects() {}
}
