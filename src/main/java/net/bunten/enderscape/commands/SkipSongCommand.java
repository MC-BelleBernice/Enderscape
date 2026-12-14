package net.bunten.enderscape.commands;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.bunten.enderscape.network.ClientboundSkipSongPayload;
import net.bunten.enderscape.registry.EnderscapeCommands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

public final class SkipSongCommand {

    public static final String NAME = "skip_song";

    public static LiteralArgumentBuilder<CommandSourceStack> builder() {
        return Commands.literal(NAME).executes(context -> execute(context.getSource()));
    }

    private static int execute(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            return EnderscapeCommands.failure(source, "no_player");
        }
        player.connection.send(new ClientboundSkipSongPayload());
        return EnderscapeCommands.success(source, NAME);
    }
}
