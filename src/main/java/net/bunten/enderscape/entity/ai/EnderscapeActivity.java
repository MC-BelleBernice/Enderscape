package net.bunten.enderscape.entity.ai;

import net.bunten.enderscape.Enderscape;
import net.bunten.enderscape.registry.RegistryHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.schedule.Activity;

public class EnderscapeActivity {

    public static final Activity ITEM_CONVERSION = register("item_conversion");

    private static Activity register(String name) {
        Activity activity = new Activity(Enderscape.id(name).toString());
        RegistryHelper.register(BuiltInRegistries.ACTIVITY, Enderscape.id(name), () -> activity);
        return activity;
    }
}
