package it.bisumto.placeable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

final class AdditionalBlockPlacements {
    static final String EXAMPLE = "minecraft:decorated_pot";
    static final String SYNTAX = "Add a support block ID or #tag. For example, " + EXAMPLE + ".";
    static final String PRIORITY = "Applies to all plants eligible for expanded placement. Plant and surface blacklists "
            + "take priority. Plants that normally need Additional Placeable Plants still need that setting.";

    private final Supplier<List<? extends String>> entries;
    private final Predicate<String> validEntry;
    private final Function<String, Block> findBlock;
    private final Function<String, TagKey<Block>> tagKey;
    private volatile Supports compiled = new Supports(List.of(), Set.of(), Set.of());

    AdditionalBlockPlacements(Supplier<List<? extends String>> entries, Predicate<String> validEntry,
                              Function<String, Block> findBlock, Function<String, TagKey<Block>> tagKey) {
        this.entries = entries;
        this.validEntry = validEntry;
        this.findBlock = findBlock;
        this.tagKey = tagKey;
    }

    boolean hasEntries() {
        return !entries.get().isEmpty();
    }

    boolean matches(BlockState floor) {
        List<? extends String> current = entries.get();
        if (current.isEmpty() || floor.isAir()) {
            return false;
        }
        Supports supports = compiled;
        if (supports.source() != current) {
            supports = compileCurrent();
        }
        if (supports.blocks().contains(floor.getBlock())) {
            return true;
        }
        for (TagKey<Block> tag : supports.tags()) {
            if (floor.is(tag)) {
                return true;
            }
        }
        return false;
    }

    private synchronized Supports compileCurrent() {
        List<? extends String> current = entries.get();
        if (compiled.source() == current) {
            return compiled;
        }

        Set<Block> blocks = new HashSet<>();
        Set<TagKey<Block>> tags = new HashSet<>();
        for (String raw : current) {
            String entry = raw.trim();
            if (!validEntry.test(entry)) {
                continue;
            }
            if (entry.startsWith("#")) {
                tags.add(tagKey.apply(entry.substring(1)));
            } else {
                Block block = findBlock.apply(entry);
                if (block != null) {
                    blocks.add(block);
                }
            }
        }
        // Cache parsed entries while testing tag membership live after datapack reloads.
        compiled = new Supports(current, Set.copyOf(blocks), Set.copyOf(tags));
        return compiled;
    }

    private record Supports(List<? extends String> source, Set<Block> blocks, Set<TagKey<Block>> tags) {}
}
