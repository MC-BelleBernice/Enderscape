package net.bunten.enderscape.fluid;

import net.bunten.enderscape.manager.VoidManager;
import net.bunten.enderscape.registry.EnderscapeBlockSounds;
import net.bunten.enderscape.registry.EnderscapeEntitySounds;
import net.bunten.enderscape.registry.EnderscapeGameRules;
import net.bunten.enderscape.registry.EnderscapeBlocks;
import net.bunten.enderscape.registry.EnderscapeItems;
import net.bunten.enderscape.registry.EnderscapeParticles;
import net.minecraft.world.item.Item;
import net.bunten.enderscape.registry.tag.EnderscapeFluidTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;

import static net.minecraft.world.level.block.LiquidBlock.POSSIBLE_FLOW_DIRECTIONS;

public class VoidLachrymaFluid {

    /** Last tickCount an entity was reported inside void lachryma (enter splash detection). */
    private static final Map<Entity, Integer> LAST_INSIDE_TICK = new WeakHashMap<>();

    public abstract static class VoidLachrymaFluidBase extends BaseFlowingFluid {

        protected VoidLachrymaFluidBase(Properties properties) {
            super(properties);
        }

        @Override
        public Item getBucket() {
            return EnderscapeItems.VOID_LACHRYMA_BUCKET.get();
        }

        @Override
        protected BlockState createLegacyBlock(FluidState state) {
            return EnderscapeBlocks.VOID_LACHRYMA.get().defaultBlockState().setValue(LiquidBlock.LEVEL, getLegacyLevel(state));
        }

        protected boolean isRandomlyTicking() {
            return true;
        }

        @Override
        public boolean canConvertToSource(FluidState state, Level level, BlockPos pos) {
            return level instanceof ServerLevel server
                    && server.getGameRules().getBoolean(EnderscapeGameRules.VOID_LACHRYMA_SOURCE_CONVERSION);
        }

        @Nullable
        @Override
        public ParticleOptions getDripParticle() {
            return EnderscapeParticles.DRIPPING_VOID_LACHRYMA.get();
        }

        @Override
        public void animateTick(Level level, BlockPos pos, FluidState fluid, RandomSource random) {
            BlockPos above = pos.above();
            if (level.getBlockState(above).isAir() && !level.getBlockState(above).isSolidRender(level, above)) {
                if (random.nextInt(4) == 0) {
                    double x = pos.getX() + random.nextDouble();
                    double y = pos.getY() + 0.05F + fluid.getHeight(level, pos) + Mth.nextDouble(random, -0.15, 0.15);
                    double z = pos.getZ() + random.nextDouble();
                    level.addParticle(EnderscapeParticles.VOID_STARS.get(), x, y, z, 0.0, 0.015, 0.0);
                }
                if (random.nextInt(300) == 0) {
                    level.playLocalSound(
                            pos.getX(),
                            pos.getY(),
                            pos.getZ(),
                            EnderscapeBlockSounds.VOID_LACHRYMA_AMBIENT,
                            SoundSource.AMBIENT,
                            Mth.nextFloat(random, 0.4F, 0.8F),
                            Mth.nextFloat(random, 0.8F, 1.2F),
                            false
                    );
                }
            }
        }

        @Override
        protected void beforeDestroyingBlock(LevelAccessor level, BlockPos pos, BlockState state) {
            BlockEntity blockEntity = state.hasBlockEntity() ? level.getBlockEntity(pos) : null;
            Block.dropResources(state, level, pos, blockEntity);
        }

    }

    public static void playFreezeWaterEffects(Level level, BlockPos pos) {
        level.playLocalSound(pos, EnderscapeBlockSounds.VOID_LACHRYMA_FREEZE_WATER, SoundSource.BLOCKS, 0.75F, 1.0F, true);

        for (int i = 0; i < 8; i++) {
            level.addParticle(
                    EnderscapeParticles.SNOWFLAKE.get(),
                    pos.getX() + level.getRandom().nextDouble(),
                    pos.getY() + 1.2,
                    pos.getZ() + level.getRandom().nextDouble(),
                    0.0,
                    0.0,
                    0.0
            );
        }
    }

    /**
     * Client+server collision hook from {@link net.bunten.enderscape.block.VoidLachrymaBlock}
     * (stand-in for 3.0.7 {@code onEntityFluidEnter}).
     */
    public static void onEntityInsideFluid(Entity entity) {
        // 3.0.7 uses Entity.firstTick (protected); tickCount == 0 is the same spawn-frame window.
        if (entity.tickCount == 0 || entity.isSpectator()) {
            return;
        }
        Integer last = LAST_INSIDE_TICK.put(entity, entity.tickCount);
        boolean entered = last == null || entity.tickCount - last > 1;
        if (entered) {
            doSplashEffect(entity);
        }
    }

    public static void doSplashEffect(Entity entity) {
        Entity controller = entity.getControllingPassenger();
        if (controller == null) {
            controller = entity;
        }

        RandomSource random = entity.getRandom();
        EntityDimensions dimensions = entity.getDimensions(entity.getPose());
        Vec3 movement = controller.getDeltaMovement();

        float volumeModifier = controller == entity ? 0.2F : 0.9F;
        float speed = Math.min(1.0F, (float) Math.sqrt(movement.x * movement.x * 0.2F + movement.y * movement.y + movement.z * movement.z * 0.2F) * volumeModifier);
        float yt = Mth.floor(entity.getY());

        entity.playSound(
                speed < 0.25F ? EnderscapeEntitySounds.VOID_SPLASH.get() : EnderscapeEntitySounds.VOID_SPLASH_HEAVY.get(),
                speed,
                1.0F + (random.nextFloat() - random.nextFloat()) * 0.4F
        );
        for (int i = 0; i < 1.0F + dimensions.width() * 20.0F; i++) {
            double xo = (random.nextDouble() * 2.0 - 1.0) * dimensions.width();
            double zo = (random.nextDouble() * 2.0 - 1.0) * dimensions.width();
            entity.level().addParticle(
                    EnderscapeParticles.VOID_SPLASH.get(),
                    entity.getX() + xo,
                    yt + 1.0F,
                    entity.getZ() + zo,
                    movement.x,
                    movement.y,
                    movement.z
            );
        }

        entity.gameEvent(GameEvent.SPLASH);
    }

    public static void applyEntityInsideEffects(Entity entity) {
        entity.clearFire();
        if (!entity.level().isClientSide()) {
            VoidManager.modifyVoidTicks(entity, value -> value + (VoidManager.MAXIMUM_VOID_TICKS / 20));
            VoidManager.modifyVoidTickDownDelay(entity, value -> Math.max(value, VoidManager.MAXIMUM_VOID_TICKS));
        }
    }

    public static class Source extends VoidLachrymaFluidBase {

        public Source(Properties properties) {
            super(properties);
        }

        @Override
        public int getAmount(FluidState state) {
            return 8;
        }

        @Override
        public boolean isSource(FluidState state) {
            return true;
        }
    }

    public static class Flowing extends VoidLachrymaFluidBase {

        public Flowing(Properties properties) {
            super(properties);
        }

        @Override
        protected void createFluidStateDefinition(StateDefinition.Builder<Fluid, FluidState> builder) {
            super.createFluidStateDefinition(builder);
            builder.add(LEVEL);
        }

        @Override
        public int getAmount(FluidState state) {
            return state.getValue(LEVEL);
        }

        @Override
        public boolean isSource(FluidState state) {
            return false;
        }
    }

    public static void shouldSpreadLiquidTail(Level level, BlockPos pos, FlowingFluid fluid) {
        liquidInteraction(level, pos, fluid, FluidTags.LAVA, 1501, other -> other.isSource() ? Blocks.OBSIDIAN : Blocks.BASALT);
        liquidInteraction(level, pos, fluid, FluidTags.WATER, -624644, other -> Blocks.PACKED_ICE);
    }

    private static boolean liquidInteraction(Level level, BlockPos pos, FlowingFluid fluid, TagKey<Fluid> fluids, int levelEventId, Function<FluidState, Block> result) {
        if (fluid.builtInRegistryHolder().is(fluids)) {
            for (Direction direction : POSSIBLE_FLOW_DIRECTIONS) {
                BlockPos neighbor = pos.relative(direction.getOpposite());
                if (level.getFluidState(neighbor).is(EnderscapeFluidTags.VOID_LACHRYMA)) {
                    level.setBlockAndUpdate(pos, result.apply(level.getFluidState(pos)).defaultBlockState());
                    level.levelEvent(levelEventId, pos, 0);
                    return false;
                }
            }
        }
        return true;
    }
}