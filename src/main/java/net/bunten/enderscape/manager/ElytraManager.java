package net.bunten.enderscape.manager;

import net.bunten.enderscape.EnderscapeConfig;
import net.bunten.enderscape.registry.EnderscapeAttributes;
import net.bunten.enderscape.registry.EnderscapeDataAttachments;
import net.bunten.enderscape.registry.EnderscapeItemSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentType;

import java.util.function.Supplier;
import java.util.function.UnaryOperator;

public class ElytraManager {

    public static final int MAX_ELYTRA_GROUND_TICKS = 5;

    public static boolean hasGlidingJumpStrength(LivingEntity entity) {
        return EnderscapeAttributes.getBounceHeight(entity) > 0.0;
    }

    public static boolean canReboundFromGround(LivingEntity entity) {
        return hasGlidingJumpStrength(entity) && elytraGroundTicks(entity) <= MAX_ELYTRA_GROUND_TICKS;
    }

    public static boolean canReboundFromFluid(LivingEntity entity) {
        return canReboundFromGround(entity) && entity.isFallFlying() && entity.getDeltaMovement().y() > -0.5;
    }

    public static void applyGlidingExhaustion(ServerPlayer player, int distance) {
        player.causeFoodExhaustion(0.01F * distance * 0.01F);
    }

    public static void tickEntityOnGround(LivingEntity entity) {
        if (entity.onGround()) {
            damageElytraOnGround(entity);
            modifyElytraGroundTicks(entity, value -> value + 1);
        }
    }

    public static void tickEntityAtTail(LivingEntity entity) {
        if (!entity.isAlive() || entity.isSpectator()) {
            return;
        }
        if (!entity.isFallFlying() || !entity.onGround()) {
            entity.removeData(EnderscapeDataAttachments.ELYTRA_GROUND_TICKS.get());
        }
    }

    public static void tickPlayerAtTail(Player player) {
        if (!player.isAlive() || player.isSpectator()) {
            return;
        }

        if (!player.onGround() && !player.isInLiquid()) {
            int midair = player.getData(EnderscapeDataAttachments.MIDAIR_TICKS.get());
            if (midair < 10) {
                player.setData(EnderscapeDataAttachments.MIDAIR_TICKS.get(), midair + 1);
            }
        } else {
            player.removeData(EnderscapeDataAttachments.MIDAIR_TICKS.get());
        }

        tickDownThenRemove(player, EnderscapeDataAttachments.START_GLIDING_SOUND_COOLDOWN);
        tickDownThenRemove(player, EnderscapeDataAttachments.STOP_GLIDING_SOUND_COOLDOWN);

        boolean stopFlyingManually = EnderscapeConfig.getInstance().elytraSneakToStopGliding && player.isFallFlying() && player.isShiftKeyDown();
        boolean submergedWhileFlying = player.isFallFlying() && player.isUnderWater();
        if (stopFlyingManually || submergedWhileFlying) {
            player.stopFallFlying();
        }
    }

    public static void onStartFallFlying(Player player) {
        playStartOrStopGlidingSound(player, true);
        player.level().broadcastEntityEvent(player, (byte) -68);
    }

    public static void onStopFallFlying(LivingEntity entity) {
        playStartOrStopGlidingSound(entity, false);
    }

    public static boolean shouldDisallowFallFlying(LivingEntity entity, boolean onGround) {
        boolean noMidairTime = !entity.isFallFlying() && entity.getData(EnderscapeDataAttachments.MIDAIR_TICKS.get()) < 1;
        boolean sneaking = entity.isShiftKeyDown() && EnderscapeConfig.getInstance().elytraSneakToStopGliding;
        boolean cannotRebound = onGround && !canReboundFromGround(entity);
        return noMidairTime || sneaking || cannotRebound;
    }

    public static void tryPlayLandingEffects(LivingEntity entity, double start, double last) {
        if (entity.onGround() && entity.getDeltaMovement().lengthSqr() > 0.4 && !hasGlidingJumpStrength(entity)) {
            playLandingEffects(entity, start, last);
        }
    }

    public static int elytraGroundTicks(LivingEntity entity) {
        return entity.getData(EnderscapeDataAttachments.ELYTRA_GROUND_TICKS.get());
    }

    public static int midairTicks(LivingEntity entity) {
        return entity.getData(EnderscapeDataAttachments.MIDAIR_TICKS.get());
    }

    private static void modifyElytraGroundTicks(LivingEntity entity, UnaryOperator<Integer> modifier) {
        entity.setData(EnderscapeDataAttachments.ELYTRA_GROUND_TICKS.get(), modifier.apply(elytraGroundTicks(entity)));
    }

    private static void playStartOrStopGlidingSound(LivingEntity entity, boolean starting) {
        Supplier<AttachmentType<Integer>> cooldown = starting
                ? EnderscapeDataAttachments.START_GLIDING_SOUND_COOLDOWN
                : EnderscapeDataAttachments.STOP_GLIDING_SOUND_COOLDOWN;
        SoundEvent soundEvent = starting ? EnderscapeItemSounds.ELYTRA_START_GLIDING : EnderscapeItemSounds.ELYTRA_STOP_GLIDING;

        boolean configAllows = EnderscapeConfig.getInstance().elytraAddOpenCloseSounds;
        boolean hasGlider = !findFirstGlider(entity).isEmpty();

        if (entity.level() instanceof ServerLevel server && !entity.hasData(cooldown.get()) && configAllows && hasGlider) {
            server.playSound(null, entity.getX(), entity.getY(), entity.getZ(), soundEvent, entity.getSoundSource(), 1.0F, Mth.nextFloat(entity.getRandom(), 0.8F, 1.2F));
            entity.setData(cooldown.get(), 2);
        }
    }

    private static void damageElytraOnGround(LivingEntity entity) {
        if (entity.isFallFlying() && elytraGroundTicks(entity) > 0 && elytraGroundTicks(entity) % 3 == 0) {
            ItemStack stack = findFirstGlider(entity);
            if (!stack.isEmpty()) {
                stack.hurtAndBreak(1, entity, entity.getEquipmentSlotForItem(stack));
            }
        }
    }

    private static ItemStack findFirstGlider(LivingEntity entity) {
        // 1.21.1 has no LivingEntity.canGlideUsing; scan all slots with canElytraFly (3.0.7 parity).
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (!stack.isEmpty() && stack.canElytraFly(entity)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    private static void playLandingEffects(LivingEntity entity, double start, double last) {
        entity.level().playSound(null, entity.getX(), entity.getY(), entity.getZ(), EnderscapeItemSounds.ELYTRA_LAND, SoundSource.PLAYERS, 1, 1);
        if (entity.level() instanceof ServerLevel server) {
            double difference = start - last;
            float severity = (float) (difference * 10.0 - 3.0);
            Vec3 pos = entity.position();
            int count = (int) (Mth.clamp(entity.getDeltaMovement().lengthSqr() * 40, 5, 100) + (entity.fallDistance + severity) * 5);
            server.sendParticles(ParticleTypes.POOF, pos.x, pos.y + 0.2, pos.z, count, 0, 0, 0, 0.3);
            server.sendParticles(ParticleTypes.EXPLOSION, pos.x, pos.y + 0.2, pos.z, 1, 0, 0, 0, 0.3);
        }
    }

    private static void tickDownThenRemove(Player player, Supplier<AttachmentType<Integer>> type) {
        if (player.hasData(type.get())) {
            int next = player.getData(type.get()) - 1;
            if (next <= 0) {
                player.removeData(type.get());
            } else {
                player.setData(type.get(), next);
            }
        }
    }
}
