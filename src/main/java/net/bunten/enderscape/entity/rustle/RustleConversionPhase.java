package net.bunten.enderscape.entity.rustle;

public enum RustleConversionPhase {
    INACTIVE,
    BEGINNING,
    CONVERTING,
    ENDING;

    public static RustleConversionPhase byId(int id) {
        RustleConversionPhase[] values = values();
        if (id < 0 || id >= values.length) {
            return INACTIVE;
        }
        return values[id];
    }
}
