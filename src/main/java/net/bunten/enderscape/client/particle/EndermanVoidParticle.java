package net.bunten.enderscape.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class EndermanVoidParticle extends TextureSheetParticle {
    private final double xStart;
    private final double yStart;
    private final double zStart;

    protected EndermanVoidParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z);
        pickSprite(sprites);

        this.xd = xd;
        this.yd = yd;
        this.zd = zd;

        this.x = x;
        this.y = y;
        this.z = z;

        xStart = x;
        yStart = y;
        zStart = z;

        quadSize = 0.1F * (random.nextFloat() * 0.2F + 0.5F);
        rCol *= (1 - (level.getRandom().nextFloat() * 0.6F));
        lifetime = 40 + random.nextInt(10);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    public void move(double xa, double ya, double za) {
        setBoundingBox(getBoundingBox().move(xa, ya, za));
        setLocationFromBoundingbox();
    }

    @Override
    public float getQuadSize(float partialTicks) {
        float progress = (age + partialTicks) / lifetime;
        progress = 1.0F - progress;
        progress *= progress;
        progress = 1.0F - progress;
        return (quadSize * progress) * 0.3F;
    }

    @Override
    public int getLightColor(float delta) {
        return Math.max(160, super.getLightColor(delta));
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;

        if (age++ >= lifetime) {
            remove();
        } else {
            float progress = (float) age / lifetime;
            float var3 = -progress + progress * progress * 2.0F;
            float var4 = 1.0F - var3;

            x = xStart + xd * var4;
            y = yStart + yd * var4 + (1.0F - progress);
            z = zStart + zd * var4;

            alpha = 1.0F - inCubic(progress);
        }
    }

    private static float inCubic(float value) {
        return value * value * value;
    }

    @OnlyIn(Dist.CLIENT)
    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            return new EndermanVoidParticle(level, x, y, z, xd, yd, zd, sprites);
        }
    }
}
