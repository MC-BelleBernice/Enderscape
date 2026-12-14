package net.bunten.enderscape.manager;

import com.google.common.base.Stopwatch;
import net.bunten.enderscape.Enderscape;
import net.bunten.enderscape.item.crafting.VoidLachrymaRecipe;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.phys.Vec3;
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

@EventBusSubscriber(modid = Enderscape.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public class VoidLachrymaItemConversionManager {

    private static final Map<Ingredient, List<VoidLachrymaRecipe>> RECIPE_CACHE = new IdentityHashMap<>();
    private static final Logger LOGGER = LogManager.getLogger(VoidLachrymaItemConversionManager.class);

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
        LOGGER.info("Cleared void lachryma item recipe cache");
    }

    public static void onServerStarting(MinecraftServer server) {
        Stopwatch stopwatch = Stopwatch.createStarted();
        RECIPE_CACHE.clear();

        Map<Ingredient, List<VoidLachrymaRecipe>> map = new IdentityHashMap<>();
        Collection<RecipeHolder<VoidLachrymaRecipe>> recipes = server.getRecipeManager().getAllRecipesFor(VoidLachrymaRecipe.TYPE.get());

        recipes.forEach(conversion -> map.computeIfAbsent(conversion.value().input(), ignored -> new ArrayList<>()).add(conversion.value()));
        map.forEach((item, list) -> RECIPE_CACHE.put(item, Collections.unmodifiableList(list)));

        LOGGER.info("Cached {} void lachryma item recipes in {}", recipes.size(), stopwatch);
    }

    public static void tickConversion(Entity entity, ServerLevel server) {
        if (entity instanceof ItemEntity item && VoidManager.inVoidLachryma(item)) {
            for (Map.Entry<Ingredient, List<VoidLachrymaRecipe>> entry : RECIPE_CACHE.entrySet()) {
                if (entry.getKey().test(item.getItem())) {
                    for (VoidLachrymaRecipe conversion : entry.getValue()) {
                        if (canConvert(item, conversion)) {
                            convertItem(item, conversion, server);
                            return;
                        }
                    }
                }
            }
        }
    }

    public static boolean hasRecipe(ItemStack stack) {
        return RECIPE_CACHE.keySet().stream().anyMatch(ingredient -> ingredient.test(stack));
    }

    private static void convertItem(ItemEntity item, VoidLachrymaRecipe conversion, ServerLevel server) {
        Vec3 position = item.position();
        ItemStack original = item.getItem();

        server.sendParticles(conversion.particle(), position.x, position.y + 0.5, position.z, 4, 0, 0, 0, 0);

        item.setItem(conversion.createConvertedStack(original));
        item.playSound(conversion.sound().value(), 1.0F, 1.0F);
    }

    private static boolean canConvert(ItemEntity item, VoidLachrymaRecipe recipe) {
        boolean passedMinimumVoidTicks = VoidManager.getVoidTicksPercentage(item) >= recipe.minimumVoidedPercentage();
        boolean passedRandomChance = recipe.averageChance() >= item.getRandom().nextFloat();
        return passedMinimumVoidTicks && passedRandomChance;
    }
}