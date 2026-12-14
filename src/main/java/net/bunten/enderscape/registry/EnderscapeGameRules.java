package net.bunten.enderscape.registry;

import net.minecraft.world.level.GameRules;

public class EnderscapeGameRules {

    public static final GameRules.Key<GameRules.BooleanValue> VOID_DAMAGE_OVERRIDES_HEALTH = GameRules.register(
            "enderscape:void_damage_overrides_health",
            GameRules.Category.PLAYER,
            GameRules.BooleanValue.create(true)
    );

    public static final GameRules.Key<GameRules.BooleanValue> VOID_LACHRYMA_SOURCE_CONVERSION = GameRules.register(
            "enderscape:void_lachryma_source_conversion",
            GameRules.Category.UPDATES,
            GameRules.BooleanValue.create(false)
    );
}
