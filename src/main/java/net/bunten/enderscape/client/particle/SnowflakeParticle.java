package net.bunten.enderscape.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ExplodeParticle;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class SnowflakeParticle extends ExplodeParticle {

    protected SnowflakeParticle(ClientLevel level, double x, double y, double z, double xa, double ya, double za, SpriteSet sprites) {
        super(level, x, y, z, xa, ya, za, sprites);

        setPos(x, y + 0.1F, z);

        xd = Mth.nextFloat(random, -0.025F, 0.025F);
        yd = 0.03F;
        zd = Mth.nextFloat(random, -0.025F, 0.025F);

        lifetime = Mth.nextInt(random, 90, 120);
        quadSize = Mth.nextFloat(random, 0.07F, 0.10F);
        gravity = 0.1F;
    }

    @Override
    public void tick() {
        super.tick();

        float progress = (float) age / (float) lifetime;
        alpha = 1.0F - outQuart(progress);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    private static float outQuart(float value) {
        float inverted = 1.0F - value;
        return 1.0F - inverted * inverted * inverted * inverted;
    }

    @OnlyIn(Dist.CLIENT)
    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            return new SnowflakeParticle(level, x, y, z, xd, yd, zd, sprites);
        }
    }
}
