package net.bunten.enderscape.registry;

import net.bunten.enderscape.Enderscape;
import net.bunten.enderscape.commands.GatewaysCommand;
import net.bunten.enderscape.commands.KillEnderDragonCommand;
import net.bunten.enderscape.commands.SkipSongCommand;
import net.bunten.enderscape.commands.WarpCommands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@EventBusSubscriber(modid = Enderscape.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public class EnderscapeCommands {

    public static int failure(CommandSourceStack source, String error) {
        return sendFailure(source, "failure." + error);
    }

    public static int failure(CommandSourceStack source, String prefix, String error) {
        return sendFailure(source, prefix + ".failure." + error);
    }

    private static int sendFailure(CommandSourceStack source, String key) {
        source.sendFailure(Component.translatable("commands.enderscape." + key));
        return 0;
    }

    public static int success(CommandSourceStack source, String prefix, Object... arguments) {
        MutableComponent text = Component.translatable("commands.enderscape." + prefix + ".success", arguments);
        source.sendSuccess(() -> text, true);
        return 1;
    }

    public static int successWithCount(CommandSourceStack source, String prefix, int count) {
        return successWithCount(source, prefix, count, count);
    }

    public static int successWithCount(CommandSourceStack source, String prefix, int count, Object... arguments) {
        MutableComponent text = Component.translatable("commands.enderscape." + prefix + ".success." + (count == 1 ? "single" : "multiple"), arguments);
        source.sendSuccess(() -> text, true);
        return count;
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(
                Commands.literal("enderscape").requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(WarpCommands.RandomLocation.builder())
                        .then(WarpCommands.CenterIsland.builder())
                        .then(KillEnderDragonCommand.builder())
                        .then(GatewaysCommand.builder())
                        .then(SkipSongCommand.builder())
        );
    }
}
