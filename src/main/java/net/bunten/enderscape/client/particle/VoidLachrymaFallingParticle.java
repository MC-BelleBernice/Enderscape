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

/** Fall-and-land stand-in for vanilla {@code DripParticle.FallAndLandParticle}. */
@OnlyIn(Dist.CLIENT)
public class VoidLachrymaFallingParticle extends TextureSheetParticle {

    private static final float COLOR_R = 0.18F;
    private static final float COLOR_G = 0.0F;
    private static final float COLOR_B = 0.27F;

    protected VoidLachrymaFallingParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
        super(level, x, y, z);
        pickSprite(sprites);
        setColor(COLOR_R, COLOR_G, COLOR_B);
        setSize(0.01F, 0.01F);

        gravity = 0.06F;
        lifetime = (int) (64.0 / (Math.random() * 0.8 + 0.2));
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

        if (age++ >= lifetime) {
            remove();
            return;
        }

        yd -= gravity;
        move(xd, yd, zd);
        if (removed) {
            return;
        }

        xd *= 0.98F;
        yd *= 0.98F;
        zd *= 0.98F;

        if (onGround) {
            remove();
            level.addParticle(EnderscapeParticles.LANDING_VOID_LACHRYMA.get(), x, y, z, 0.0, 0.0, 0.0);
        }
    }

    @OnlyIn(Dist.CLIENT)
    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            return new VoidLachrymaFallingParticle(level, x, y, z, sprites);
        }
    }
}
