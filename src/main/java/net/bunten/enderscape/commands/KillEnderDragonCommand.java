package net.bunten.enderscape.commands;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.bunten.enderscape.registry.EnderscapeCommands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;

import java.util.ArrayList;
import java.util.List;

public final class KillEnderDragonCommand {

    public static final String NAME = "kill_ender_dragon";

    public static LiteralArgumentBuilder<CommandSourceStack> builder() {
        return Commands.literal(NAME).executes(context -> execute(context.getSource()));
    }

    private static int execute(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        List<EnderDragon> dragons = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof EnderDragon dragon && dragon.isAlive()) {
                dragons.add(dragon);
            }
        }
        if (dragons.isEmpty()) {
            return EnderscapeCommands.failure(source, NAME, "none");
        }
        for (EnderDragon dragon : dragons) {
            dragon.kill();
        }
        return EnderscapeCommands.successWithCount(source, NAME, dragons.size());
    }
}
