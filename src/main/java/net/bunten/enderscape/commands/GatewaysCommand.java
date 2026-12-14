package net.bunten.enderscape.commands;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.bunten.enderscape.mixin.EnderDragonFightAccessor;
import net.bunten.enderscape.registry.EnderscapeCommands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.end.EndDragonFight;

public final class GatewaysCommand {

    public static final String NAME = "gateways";

    public static LiteralArgumentBuilder<CommandSourceStack> builder() {
        return Commands.literal(NAME)
                .executes(context -> execute(context.getSource(), 20))
                .then(Commands.argument("count", IntegerArgumentType.integer(1))
                        .executes(context -> execute(context.getSource(), IntegerArgumentType.getInteger(context, "count"))));
    }

    private static int execute(CommandSourceStack source, int count) {
        ServerLevel level = source.getServer().getLevel(Level.END);
        if (level == null) {
            return EnderscapeCommands.failure(source, "no_end");
        }

        EndDragonFight fight = level.getDragonFight();
        if (fight == null) {
            return EnderscapeCommands.failure(source, NAME, "no_dragon_fight");
        }

        EnderDragonFightAccessor accessor = (EnderDragonFightAccessor) fight;
        int placed = Math.min(count, accessor.getGateways().size());
        for (int index = 0; index < placed; index++) {
            accessor.callSpawnNewGateway();
        }

        if (placed == 0) {
            return EnderscapeCommands.failure(source, NAME, "none");
        }
        return EnderscapeCommands.successWithCount(source, NAME, placed);
    }
}
