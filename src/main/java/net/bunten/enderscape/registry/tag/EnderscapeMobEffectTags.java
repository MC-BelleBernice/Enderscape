package net.bunten.enderscape.registry.tag;

import net.bunten.enderscape.Enderscape;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;

public class EnderscapeMobEffectTags {

    public static final TagKey<MobEffect> UNSUPPORTED_WITH_VOIDED_HEALTH = register("unsupported_with_voided_health");

    private static TagKey<MobEffect> register(String path) {
        return TagKey.create(Registries.MOB_EFFECT, Enderscape.id(path));
    }
}