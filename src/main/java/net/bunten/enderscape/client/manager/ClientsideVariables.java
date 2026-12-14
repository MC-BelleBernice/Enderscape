package net.bunten.enderscape.client.manager;

import org.joml.Vector2i;

import java.util.ArrayList;
import java.util.List;

public class ClientsideVariables {

    public static final ClientsideVariables INSTANCE = new ClientsideVariables();

    public final List<Vector2i> playerHearts = new ArrayList<>();
    public final List<Vector2i> vehicleHearts = new ArrayList<>();

    public float outerVoidIntensity = 0.0F;

    public final OuterVoidWarning playerOuterVoidWarning = new OuterVoidWarning(true);
    public final OuterVoidWarning vehicleOuterVoidWarning = new OuterVoidWarning(false);

    public void reset() {
        playerHearts.clear();
        vehicleHearts.clear();
        outerVoidIntensity = 0;
        playerOuterVoidWarning.reset();
        vehicleOuterVoidWarning.reset();
    }

    public static class OuterVoidWarning {

        public final boolean player;

        public float lastInterval = 0.0F;
        public float warningTimestamp = 0.0F;

        public OuterVoidWarning(boolean alertsPlayer) {
            this.player = alertsPlayer;
        }

        public void reset() {
            lastInterval = 0;
            warningTimestamp = 0;
        }
    }
}
