package net.bunten.enderscape.datagen;

import net.bunten.enderscape.Enderscape;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.world.damagesource.DamageType;
import net.neoforged.neoforge.data.event.GatherDataEvent;

import static net.bunten.enderscape.registry.EnderscapeDamageTypes.*;
import static net.bunten.enderscape.registry.tag.EnderscapeDamageTypeTags.*;
import static net.minecraft.tags.DamageTypeTags.*;
import static net.minecraft.world.damagesource.DamageTypes.*;

public class EnderscapeDamageTypeTagProvider extends TagsProvider<DamageType> {

    public EnderscapeDamageTypeTagProvider(GatherDataEvent event) {
        super(event.getGenerator().getPackOutput(), Registries.DAMAGE_TYPE, event.getLookupProvider(), Enderscape.MOD_ID, event.getExistingFileHelper());
    }

    @Override
    protected void addTags(HolderLookup.Provider lookup) {
        // ENDER_PEARL / MACE_SMASH are 3.0.7+ damage types; absent on 1.21.1
        tag(RUBBLEMITES_CAN_BLOCK).add(
                ARROW,
                EXPLOSION,
                FALLING_ANVIL,
                FALLING_BLOCK,
                FALLING_STALACTITE,
                MOB_ATTACK,
                MOB_ATTACK_NO_AGGRO,
                MOB_PROJECTILE,
                PLAYER_ATTACK,
                PLAYER_EXPLOSION,
                SPIT,
                STING,
                STOMP,
                TRIDENT,
                UNATTRIBUTED_FIREBALL,
                WIND_CHARGE,
                WITHER_SKULL
        );

        tag(IS_VOID).add(
                IN_VOID_FIRE,
                OUTER_VOID,
                VOID,
                VOID_ATTACK,
                VOID_CAMPFIRE,
                VOID_LACHRYMA
        );

        tag(NO_KNOCKBACK).add(
                IN_VOID_FIRE,
                OUTER_VOID,
                STOMP,
                VOID,
                VOID_CAMPFIRE,
                VOID_LACHRYMA,
                VOID_PURIFICATION
        );

        tag(ALWAYS_MOST_SIGNIFICANT_FALL).add(OUTER_VOID);
        tag(BYPASSES_ARMOR).addTag(IS_VOID).add(VOID_PURIFICATION);
        tag(BYPASSES_COOLDOWN).add(OUTER_VOID);
        tag(BYPASSES_EFFECTS).addTag(IS_VOID);
        tag(BYPASSES_ENCHANTMENTS).addTag(IS_VOID);
        tag(BYPASSES_INVULNERABILITY).add(OUTER_VOID);
        tag(BYPASSES_RESISTANCE).addTag(IS_VOID);
        tag(BYPASSES_SHIELD).add(OUTER_VOID);
        tag(BYPASSES_WOLF_ARMOR).addTag(IS_VOID).add(VOID_PURIFICATION);
        tag(CAN_BREAK_ARMOR_STAND).add(STUN_ATTACK);
        tag(DAMAGES_HELMET).add(STOMP);
        tag(IS_PLAYER_ATTACK).add(STUN_ATTACK);
        tag(PANIC_CAUSES).add(VOID_ATTACK);
        tag(PANIC_ENVIRONMENTAL_CAUSES).add(IN_VOID_FIRE);
        tag(VOIDS_HEALTH).addTag(IS_VOID);
    }
}
