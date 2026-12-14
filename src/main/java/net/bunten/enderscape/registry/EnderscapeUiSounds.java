package net.bunten.enderscape.registry;

import net.bunten.enderscape.Enderscape;
import net.minecraft.sounds.SoundEvent;

public class EnderscapeUiSounds {

    public static final SoundEvent HEALTH_OUTER_VOID_DEATH = register("health.outer_void_death");
    public static final SoundEvent HEALTH_OUTER_VOID_WARNING = register("health.outer_void_warning");
    public static final SoundEvent HEALTH_VOID_PURIFY = register("health.void_purify");
    public static final SoundEvent RUBBLE_SHIELD_COOLDOWN_OVER = register("rubble_shield.cooldown_over");

    private static SoundEvent register(String name) {
        return Enderscape.registerSoundEvent("ui." + name);
    }
}
