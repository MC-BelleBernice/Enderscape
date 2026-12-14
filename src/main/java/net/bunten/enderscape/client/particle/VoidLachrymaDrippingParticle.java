package net.bunten.enderscape.client.particle;

import net.bunten.enderscape.registry.EnderscapeParticles;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * Hang drip stand-in for vanilla {@code DripParticle.CoolingDripHangParticle}
 * (avoids private inherited {@code type} field / mixin shadow failure).
 */
@OnlyIn(Dist.CLIENT)
public class VoidLachrymaDrippingParticle extends TextureSheetParticle {

    /** Matches 3.0.7 {@code EnderscapeParticleProviders.VOID_LACHRYMA_PARTICLE_COLOR}. */
    private static final float COLOR_R = 0.18F;
    private static final float COLOR_G = 0.0F;
    private static final float COLOR_B = 0.27F;

    protected VoidLachrymaDrippingParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
        super(level, x, y, z);
        pickSprite(sprites);
        setColor(COLOR_R, COLOR_G, COLOR_B);
        setSize(0.01F, 0.01F);

        gravity = 0.06F * 0.02F;
        lifetime = 40;
        xd = 0.0;
        yd = 0.0;
        zd = 0.0;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;

        if (lifetime-- <= 0) {
            remove();
            level.addParticle(EnderscapeParticles.FALLING_VOID_LACHRYMA.get(), x, y, z, xd, yd, zd);
            return;
        }

        yd -= gravity;
        move(xd, yd, zd);
        xd *= 0.98F;
        yd *= 0.98F;
        zd *= 0.98F;
    }

    @OnlyIn(Dist.CLIENT)
    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            return new VoidLachrymaDrippingParticle(level, x, y, z, sprites);
        }
    }
}
