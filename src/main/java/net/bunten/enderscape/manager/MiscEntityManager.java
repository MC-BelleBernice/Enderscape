package net.bunten.enderscape.manager;

import net.bunten.enderscape.block.VoidShaleBlock;
import net.bunten.enderscape.registry.EnderscapeDataAttachments;
import net.bunten.enderscape.registry.EnderscapeMobEffects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentType;

import java.util.function.Supplier;
import java.util.function.UnaryOperator;

public class MiscEntityManager {

    public static void tickTail(LivingEntity entity) {
        if (entity.level().isClientSide()) {
            return;
        }

        boolean standingStill = entity.position().distanceToSqr(lastPosition(entity)) < 0.000001 && entity.onGround();
        if (standingStill && entity.getBlockStateOn().getBlock() instanceof VoidShaleBlock) {
            if (entity.level() instanceof ServerLevel level) {
                VoidShaleBlock.onEntityIdle(level, entity, idleTicks(entity));
            }
            modifyIdleTicks(entity, value -> value + 1);
        } else {
            setIdleTicks(entity, 0);
        }

        if (entity.hasEffect(EnderscapeMobEffects.STUNNED)) {
            entity.setData(EnderscapeDataAttachments.STUN_TICKS.get(), entity.getEffect(EnderscapeMobEffects.STUNNED).getDuration());
        }

        setLastPosition(entity, entity.position());
    }

    public static Vec3 lastPosition(LivingEntity entity) {
        return entity.getData(EnderscapeDataAttachments.LAST_POSITION.get());
    }

    public static void setLastPosition(LivingEntity entity, Vec3 value) {
        entity.setData(EnderscapeDataAttachments.LAST_POSITION.get(), value);
    }

    public static int idleTicks(LivingEntity entity) {
        return entity.getData(EnderscapeDataAttachments.IDLE_TICKS.get());
    }

    public static void setIdleTicks(LivingEntity entity, int value) {
        Supplier<AttachmentType<Integer>> type = EnderscapeDataAttachments.IDLE_TICKS;
        if (value <= 0) {
            entity.removeData(type.get());
        } else {
            entity.setData(type.get(), value);
        }
    }

    public static void modifyIdleTicks(LivingEntity entity, UnaryOperator<Integer> modifier) {
        setIdleTicks(entity, modifier.apply(idleTicks(entity)));
    }
}
