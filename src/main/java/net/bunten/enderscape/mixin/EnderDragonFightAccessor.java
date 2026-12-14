package net.bunten.enderscape.mixin;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(EndDragonFight.class)
public interface EnderDragonFightAccessor {

    @Accessor("gateways")
    ObjectArrayList<Integer> getGateways();

    @Invoker("spawnNewGateway")
    void callSpawnNewGateway();
}
