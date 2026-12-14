package net.bunten.enderscape.client.mixin;

import net.bunten.enderscape.manager.EndHavenManager;
import net.bunten.enderscape.network.ServerboundRespawnFromEndHavenPayload;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fabric 3.0.7 layout: Haven button at original respawn Y ({@code height/4 + 72});
 * respawn + title-screen buttons shift down +24 so nothing overlaps.
 */
@Mixin(DeathScreen.class)
public abstract class DeathScreenMixin extends Screen {

    @Shadow
    @Final
    private boolean hardcore;

    protected DeathScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void Enderscape$addHavenButton(CallbackInfo ci) {
        if (minecraft == null || minecraft.player == null) {
            return;
        }
        if (!EndHavenManager.promptHavenRespawnChoice(minecraft.player)) {
            return;
        }

        Component respawnKey = hardcore
                ? Component.translatable("deathScreen.spectate")
                : Component.translatable("deathScreen.respawn");
        Component titleKey = Component.translatable("deathScreen.titleScreen");

        Button respawnButton = null;
        Button titleButton = null;
        for (GuiEventListener listener : children()) {
            if (!(listener instanceof Button button)) {
                continue;
            }
            if (button.getMessage().equals(respawnKey)) {
                respawnButton = button;
            } else if (button.getMessage().equals(titleKey)) {
                titleButton = button;
            }
        }

        int havenY = height / 4 + 72;
        if (respawnButton != null) {
            // If vanilla already placed respawn at havenY, shift it; keep Haven at original slot.
            if (respawnButton.getY() == havenY) {
                respawnButton.setY(havenY + 24);
            } else {
                respawnButton.setY(respawnButton.getY() + 24);
            }
        }
        if (titleButton != null) {
            titleButton.setY(titleButton.getY() + 24);
        }

        Component message = hardcore
                ? Component.translatable("screen.enderscape.death.spectate_from_end_haven")
                : Component.translatable("screen.enderscape.death.respawn_from_end_haven");
        addRenderableWidget(Button.builder(message, self -> {
            PacketDistributor.sendToServer(new ServerboundRespawnFromEndHavenPayload());
            minecraft.player.respawn();
            self.active = false;
        }).bounds(width / 2 - 100, havenY, 200, 20).build());
    }
}
