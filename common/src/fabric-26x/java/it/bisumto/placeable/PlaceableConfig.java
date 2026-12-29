package it.bisumto.placeable;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public class PlaceableConfig {
    public static final FabricConfigStore.ListValue PLACEMENT_BLACKLIST = new FabricConfigStore.ListValue(0);
    public static final FabricConfigStore.ListValue WORLDGEN_BLACKLIST = new FabricConfigStore.ListValue(1);
    public static final FabricConfigStore.ListValue PLANT_PLACEMENT_BLACKLIST = new FabricConfigStore.ListValue(2);
    public static final FabricConfigStore.ListValue PLANT_WORLDGEN_BLACKLIST = new FabricConfigStore.ListValue(3);
    public static final FabricConfigStore.ListValue ADDITIONAL_PLACEABLE_PLANTS = new FabricConfigStore.ListValue(4);
    public static final FabricConfigStore.ListValue ADDITIONAL_BLOCK_PLACEMENTS =
            new FabricConfigStore.ListValue(FabricConfigStore.ADDITIONAL_BLOCK_PLACEMENTS_INDEX);
    public static final FabricConfigStore.BooleanValue DISABLE_EXPANDED_WORLDGEN_PLACEMENT = new FabricConfigStore.BooleanValue();

    private static final AdditionalBlockPlacements BLOCK_PLACEMENTS = new AdditionalBlockPlacements(
            ADDITIONAL_BLOCK_PLACEMENTS::get,
            PlaceableConfig::isValidConfigEntry,
            id -> BuiltInRegistries.BLOCK.getOptional(Identifier.parse(id)).orElse(null),
            id -> TagKey.create(Registries.BLOCK, Identifier.parse(id)));

    static boolean hasAdditionalBlockPlacements() {
        return BLOCK_PLACEMENTS.hasEntries();
    }

    static boolean isAdditionalSupport(BlockState floor) {
        return BLOCK_PLACEMENTS.matches(floor);
    }

    public static boolean isValidConfigEntry(String entry) { return isValidBlacklistEntry(entry); }

    private static boolean isValidBlacklistEntry(Object value) {
        if (!(value instanceof String entry)) {
            return false;
        }

        entry = entry.trim();
        if (entry.isEmpty()) {
            return false;
        }

        if (entry.startsWith("#")) {
            return parseIdentifier(entry.substring(1)) != null;
        }

        return parseIdentifier(entry) != null;
    }

    private static Identifier parseIdentifier(String value) {
        try {
            return Identifier.parse(value);
        } catch (Exception ignored) {
            return null;
        }
    }

    public static boolean isBlacklistedFloor(BlockState state, boolean worldgen) {
        if (matchesBlacklist(state, PLACEMENT_BLACKLIST.get())) {
            return true;
        }

        return worldgen && matchesBlacklist(state, WORLDGEN_BLACKLIST.get());
    }

    public static boolean isBlacklistedPlant(BlockState state, boolean worldgen) {
        if (matchesBlacklist(state, PLANT_PLACEMENT_BLACKLIST.get())) {
            return true;
        }

        return worldgen && matchesBlacklist(state, PLANT_WORLDGEN_BLACKLIST.get());
    }

    public static boolean shouldSkipExpandedWorldgenPlacement(boolean worldgen) {
        return worldgen && DISABLE_EXPANDED_WORLDGEN_PLACEMENT.get();
    }

    public static boolean isAdditionalPlaceablePlant(BlockState state) {
        return matchesBlacklist(state, ADDITIONAL_PLACEABLE_PLANTS.get());
    }

    private static boolean matchesBlacklist(BlockState state, List<? extends String> entries) {
        if (entries.isEmpty()) {
            return false;
        }

        for (String rawEntry : entries) {
            String entry = rawEntry.trim();

            if (entry.startsWith("#")) {
                Identifier tagId = parseIdentifier(entry.substring(1));
                if (tagId != null) {
                    TagKey<Block> tag = TagKey.create(Registries.BLOCK, tagId);
                    if (state.is(tag)) {
                        return true;
                    }
                }
            } else {
                Identifier blockId = parseIdentifier(entry);
                if (blockId != null && BuiltInRegistries.BLOCK.getOptional(blockId).filter(state::is).isPresent()) {
                    return true;
                }
            }
        }

        return false;
    }
}
