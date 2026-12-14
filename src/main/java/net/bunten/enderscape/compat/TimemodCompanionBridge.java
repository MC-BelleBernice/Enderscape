package net.bunten.enderscape.compat;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;

/**
 * Optional soft link to timemodcompanion Enderscape reinventions (glow particles, end flash) without a compile dependency.
 */
public final class TimemodCompanionBridge {

    private static final String COMPANION_MOD_ID = "timemodcompanion";
    private static final String GLOW_PARTICLES_CLASS = "com.timemod.timemodcompanion.enderscape.EnderscapeGlowParticles";

    private static volatile boolean glowLookupFailed;
    private static volatile Method defaultGlowMethod;
    private static volatile Method chargingGlowMethod;

    private TimemodCompanionBridge() {
    }

    public static boolean isCompanionLoaded() {
        return ModList.get().isLoaded(COMPANION_MOD_ID);
    }

    public static void addDefaultGlow(Level level, double x, double y, double z, double xd, double yd, double zd) {
        level.addParticle(resolveDefaultGlow(), x, y, z, xd, yd, zd);
    }

    public static void addChargingGlow(Level level, double x, double y, double z, double xd, double yd, double zd) {
        level.addParticle(resolveChargingGlow(), x, y, z, xd, yd, zd);
    }

    public static void sendDefaultGlow(
            ServerLevel level,
            double x,
            double y,
            double z,
            int count,
            double xOffset,
            double yOffset,
            double zOffset,
            double speed
    ) {
        level.sendParticles(resolveDefaultGlow(), x, y, z, count, xOffset, yOffset, zOffset, speed);
    }

    private static ParticleOptions resolveDefaultGlow() {
        return resolveCompanionGlow(false);
    }

    private static ParticleOptions resolveChargingGlow() {
        return resolveCompanionGlow(true);
    }

    private static ParticleOptions resolveCompanionGlow(boolean charging) {
        if (!isCompanionLoaded() || glowLookupFailed) {
            return ParticleTypes.GLOW;
        }
        try {
            if (defaultGlowMethod == null) {
                Class<?> glowClass = Class.forName(GLOW_PARTICLES_CLASS);
                defaultGlowMethod = glowClass.getMethod("defaultGlow");
                chargingGlowMethod = glowClass.getMethod("charging");
            }
            Method method = charging ? chargingGlowMethod : defaultGlowMethod;
            return (ParticleOptions) method.invoke(null);
        } catch (ReflectiveOperationException ignored) {
            glowLookupFailed = true;
            return ParticleTypes.GLOW;
        }
    }
}