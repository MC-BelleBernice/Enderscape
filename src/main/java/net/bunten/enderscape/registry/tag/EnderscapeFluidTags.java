package net.bunten.enderscape.registry.tag;

import net.bunten.enderscape.Enderscape;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;

public class EnderscapeFluidTags {

    public static final TagKey<Fluid> VOID_LACHRYMA = register("void_lachryma");

    private static TagKey<Fluid> register(String path) {
        return TagKey.create(Registries.FLUID, Enderscape.id(path));
    }
}