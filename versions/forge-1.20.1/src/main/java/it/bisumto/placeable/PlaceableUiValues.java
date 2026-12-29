package it.bisumto.placeable;

import java.util.ArrayList;
import java.util.List;

/** Config I/O for the UI. Existing Forge/NeoForge TOML keys and rules are unchanged. */
final class PlaceableUiValues {
    static final int ADDITIONAL_BLOCK_PLACEMENTS = 5;

    private PlaceableUiValues() {}

    static List<String> read(int index) {
        List<? extends String> values = switch (index) {
            case 0 -> PlaceableConfig.PLACEMENT_BLACKLIST.get();
            case 1 -> PlaceableConfig.WORLDGEN_BLACKLIST.get();
            case 2 -> PlaceableConfig.PLANT_PLACEMENT_BLACKLIST.get();
            case 3 -> PlaceableConfig.PLANT_WORLDGEN_BLACKLIST.get();
            case 4 -> PlaceableConfig.ADDITIONAL_PLACEABLE_PLANTS.get();
            case ADDITIONAL_BLOCK_PLACEMENTS -> PlaceableConfig.ADDITIONAL_BLOCK_PLACEMENTS.get();
            default -> throw new IllegalArgumentException("Invalid list " + index);
        };
        return new ArrayList<>(values);
    }

    static void write(int index, List<String> entries) {
        ArrayList<String> copy = new ArrayList<>(entries);
        switch (index) {
            case 0 -> PlaceableConfig.PLACEMENT_BLACKLIST.set(copy);
            case 1 -> PlaceableConfig.WORLDGEN_BLACKLIST.set(copy);
            case 2 -> PlaceableConfig.PLANT_PLACEMENT_BLACKLIST.set(copy);
            case 3 -> PlaceableConfig.PLANT_WORLDGEN_BLACKLIST.set(copy);
            case 4 -> PlaceableConfig.ADDITIONAL_PLACEABLE_PLANTS.set(copy);
            case ADDITIONAL_BLOCK_PLACEMENTS -> PlaceableConfig.ADDITIONAL_BLOCK_PLACEMENTS.set(copy);
            default -> throw new IllegalArgumentException("Invalid list " + index);
        }
        PlaceableConfig.SPEC.save();
    }

    static boolean worldgenEnabled() {
        return !PlaceableConfig.DISABLE_EXPANDED_WORLDGEN_PLACEMENT.get();
    }

    static void setWorldgenEnabled(boolean enabled) {
        PlaceableConfig.DISABLE_EXPANDED_WORLDGEN_PLACEMENT.set(!enabled);
        PlaceableConfig.SPEC.save();
    }
}
