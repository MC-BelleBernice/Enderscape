package net.bunten.enderscape.manager;

import com.google.common.base.Stopwatch;
import net.bunten.enderscape.Enderscape;
import net.bunten.enderscape.item.crafting.RustleRecipe;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@EventBusSubscriber(modid = Enderscape.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public class RustleItemConversionManager {

    private static final Map<Ingredient, List<RustleRecipe>> RECIPE_CACHE = new IdentityHashMap<>();
    private static final Logger LOGGER = LogManager.getLogger(RustleItemConversionManager.class);

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        onServerStarting(event.getServer());
    }

    /**
     * Matches Fabric 3.0.7 {@code ServerLifecycleEvents.END_DATA_PACK_RELOAD} (success):
     * rebuild when {@code /reload} syncs all players ({@code player == null}).
     */
    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) {
            onServerStarting(event.getPlayerList().getServer());
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        RECIPE_CACHE.clear();
        LOGGER.info("Cleared rustle item recipe cache");
    }

    public static void onServerStarting(MinecraftServer server) {
        Stopwatch stopwatch = Stopwatch.createStarted();
        RECIPE_CACHE.clear();

        Map<Ingredient, List<RustleRecipe>> map = new IdentityHashMap<>();
        Collection<RecipeHolder<RustleRecipe>> recipes = server.getRecipeManager().getAllRecipesFor(RustleRecipe.TYPE.get());

        recipes.forEach(conversion -> map.computeIfAbsent(conversion.value().input(), ignored -> new ArrayList<>()).add(conversion.value()));
        map.forEach((item, list) -> RECIPE_CACHE.put(item, Collections.unmodifiableList(list)));

        LOGGER.info("Cached {} rustle item recipes in {}", recipes.size(), stopwatch);
    }

    public static Optional<RustleRecipe> getRecipeFor(ItemStack stack) {
        for (Map.Entry<Ingredient, List<RustleRecipe>> entry : RECIPE_CACHE.entrySet()) {
            if (entry.getKey().test(stack)) {
                return Optional.of(entry.getValue().getFirst());
            }
        }
        return Optional.empty();
    }
}
