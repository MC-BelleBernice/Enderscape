package net.bunten.enderscape.registry;

import net.bunten.enderscape.Enderscape;
import net.bunten.enderscape.fluid.VoidLachrymaFluid;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.material.FlowingFluid;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

public class EnderscapeFluids {

    /** Lava-equivalent pointed-dripstone fill chance from vanilla / NeoForge water-lava split. */
    private static final float VOID_LACHRYMA_DRIPSTONE_CHANCE = 0.05859375F;

    public static final Supplier<FluidType> VOID_LACHRYMA_TYPE = RegistryHelper.register(
            NeoForgeRegistries.FLUID_TYPES,
            Enderscape.id("void_lachryma"),
            () -> new FluidType(FluidType.Properties.create()
                    .descriptionId("fluid_type.enderscape.void_lachryma")
                    .lightLevel(8)
                    .density(1500)
                    .viscosity(3000)
                    .motionScale(0.007)
                    .canExtinguish(true)
                    .canConvertToSource(false)
                    .fallDistanceModifier(0.0F)
                    .sound(SoundActions.BUCKET_FILL, EnderscapeItemSounds.VOID_LACHRYMA_BUCKET_FILL)
                    .sound(SoundActions.BUCKET_EMPTY, EnderscapeItemSounds.VOID_LACHRYMA_BUCKET_EMPTY)
                    .sound(SoundActions.CAULDRON_DRIP, SoundEvents.POINTED_DRIPSTONE_DRIP_WATER_INTO_CAULDRON)) {
                @Override
                public @Nullable DripstoneDripInfo getDripInfo() {
                    return new DripstoneDripInfo(
                            VOID_LACHRYMA_DRIPSTONE_CHANCE,
                            EnderscapeParticles.DRIPPING_VOID_LACHRYMA.get(),
                            EnderscapeBlocks.VOID_LACHRYMA_CAULDRON.get()
                    );
                }
            }
    );

    public static final Supplier<FlowingFluid> VOID_LACHRYMA_FLOWING = RegistryHelper.register(
            BuiltInRegistries.FLUID,
            Enderscape.id("flowing_void_lachryma"),
            () -> new VoidLachrymaFluid.Flowing(voidLachrymaProperties())
    );

    public static final Supplier<FlowingFluid> VOID_LACHRYMA_SOURCE = RegistryHelper.register(
            BuiltInRegistries.FLUID,
            Enderscape.id("void_lachryma"),
            () -> new VoidLachrymaFluid.Source(voidLachrymaProperties())
    );

    private static BaseFlowingFluid.Properties voidLachrymaProperties() {
        return new BaseFlowingFluid.Properties(VOID_LACHRYMA_TYPE, VOID_LACHRYMA_SOURCE, VOID_LACHRYMA_FLOWING)
                .slopeFindDistance(4)
                .levelDecreasePerBlock(2)
                .tickRate(10)
                .explosionResistance(100.0F);
    }
}