package com.uchihaultimate.event;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.common.Tags;
import net.minecraftforge.registries.ForgeRegistries;

/** Quais mobs do Narutoto deixam cadaver (regra original do addon Extracao de Olhos, sem a parte do Edo Tensei). */
public final class CorpseRules {
    private CorpseRules() {}

    private static final TagKey<EntityType<?>> NO_LIFE = TagKey.create(Registries.ENTITY_TYPE, new ResourceLocation("forge", "no_life"));
    private static final TagKey<EntityType<?>> CLONE = TagKey.create(Registries.ENTITY_TYPE, new ResourceLocation("forge", "clone"));

    /** Pedacos de id que indicam jutsu, invocacao ou bijuu: nunca deixam corpo. */
    private static final String[] NOT_NINJA_WORDS = {
            "kurama", "gamabunta", "bunta", "gamakichi", "gamatatsu", "bijuu", "tailed", "shukaku", "matatabi",
            "isobu", "son_goku", "kokuo", "saiken", "choumei", "gyuki", "gyuuki", "toad", "sapo", "susanoo", "jutsu",
            "katon", "suiton", "doton", "fuuton", "raiton", "mokuton", "fireball", "fire_ball", "shuriken",
            "rasengan", "chidori", "dragon", "beam", "chakra", "summon", "clone", "bunshin", "projectile",
            "dummy", "snake", "manda", "slug", "katsuyu", "wolf", "hawk", "crow", "tiger"
    };
    private static final float MAX_NINJA_WIDTH = 1.0F;
    private static final float MIN_NINJA_HEIGHT = 1.2F;
    private static final float MAX_NINJA_HEIGHT = 2.5F;

    /** So os ninjas (NPCs humanoides) do Narutoto deixam corpo no chao. */
    public static boolean isNinjaCorpse(Entity entity) {
        if (!(entity instanceof Mob)) return false;
        EntityType<?> type = entity.getType();
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(type);
        if (key == null || !key.getNamespace().equals("narutoto")) return false;
        if (type.getCategory() == MobCategory.MISC) return false;
        if (type.is(NO_LIFE) || type.is(CLONE) || type.is(Tags.EntityTypes.BOSSES)) return false;
        String path = key.getPath().toLowerCase(java.util.Locale.ROOT);
        for (String word : NOT_NINJA_WORDS) if (path.contains(word)) return false;
        if (type.getWidth() > MAX_NINJA_WIDTH) return false;
        float h = type.getHeight();
        return h >= MIN_NINJA_HEIGHT && h <= MAX_NINJA_HEIGHT;
    }
}
