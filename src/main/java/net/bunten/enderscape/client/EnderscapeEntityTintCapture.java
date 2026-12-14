package net.bunten.enderscape.client;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * Shared ThreadLocals for void/stun body + armor tint during LivingEntityRenderer.render.
 * Must live outside {@code client.mixin} — Mixin forbids direct references into mixin packages.
 */
@OnlyIn(Dist.CLIENT)
public final class EnderscapeEntityTintCapture {

    public static final ThreadLocal<LivingEntity> ENTITY = new ThreadLocal<>();
    public static final ThreadLocal<Float> PARTIAL = new ThreadLocal<>();

    private EnderscapeEntityTintCapture() {
    }
}
