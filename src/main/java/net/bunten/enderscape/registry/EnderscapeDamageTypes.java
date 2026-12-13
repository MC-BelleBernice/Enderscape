package net.bunten.enderscape.registry;

import net.bunten.enderscape.Enderscape;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageScaling;
import net.minecraft.world.damagesource.DamageType;

import java.util.ArrayList;
import java.util.List;

public class EnderscapeDamageTypes {

    public static final List<ResourceKey<DamageType>> DAMAGE_TYPES = new ArrayList<>();

    public static final ResourceKey<DamageType> IN_VOID_FIRE = register("in_void_fire");
    public static final ResourceKey<DamageType> OUTER_VOID = register("outer_void");
    public static final ResourceKey<DamageType> STOMP = register("stomp");
    public static final ResourceKey<DamageType> STUN_ATTACK = register("stun_attack");
    public static final ResourceKey<DamageType> VOID = register("void");
    public static final ResourceKey<DamageType> VOID_ATTACK = register("void_attack");
    public static final ResourceKey<DamageType> VOID_CAMPFIRE = register("void_campfire");
    public static final ResourceKey<DamageType> VOID_LACHRYMA = register("void_lachryma");
    public static final ResourceKey<DamageType> VOID_PURIFICATION = register("void_purification");

    public void bootstrap(BootstrapContext<DamageType> context) {
        register(context, IN_VOID_FIRE, "enderscape_in_void_fire", 0.1F);
        register(context, OUTER_VOID, "enderscape_void", 0.0F);
        register(context, STOMP, "enderscape_stomp", 0.1F);
        register(context, STUN_ATTACK, "player", 0.1F);
        register(context, VOID, "enderscape_void", 0.0F);
        register(context, VOID_ATTACK, "enderscape_void_attack", 0.1F);
        register(context, VOID_CAMPFIRE, "enderscape_in_void_fire", 0.0F);
        register(context, VOID_LACHRYMA, "enderscape_void_lachryma", 0.0F);
        register(context, VOID_PURIFICATION, "enderscape_void_purification", 0.0F);
    }

    private static void register(BootstrapContext<DamageType> context, ResourceKey<DamageType> key, String messageId, float exhaustion) {
        context.register(key, new DamageType(messageId, DamageScaling.WHEN_CAUSED_BY_LIVING_NON_PLAYER, exhaustion));
    }

    private static ResourceKey<DamageType> register(String name) {
        ResourceKey<DamageType> key = ResourceKey.create(Registries.DAMAGE_TYPE, Enderscape.id(name));
        DAMAGE_TYPES.add(key);
        return key;
    }
}