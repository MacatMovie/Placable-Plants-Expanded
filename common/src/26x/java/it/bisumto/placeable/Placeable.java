package it.bisumto.placeable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

// The value here should match an entry in the META-INF/neoforge.mods.toml file
@Mod("placeable")
public class Placeable {

    // Directly reference a log4j logger.
    private static final Logger LOGGER = LogManager.getLogger("placeable");

    public Placeable(ModContainer modContainer) {
        // FML 12.0.8 (NeoForge 26.3.0.37-beta+) renamed COMMON to LOCAL.
        // Resolve by name to keep the shared 26.x source compatible with older FML.
        // Use the original filename so existing players keep their settings.
        modContainer.registerConfig(resolveLocalConfigType(), PlaceableConfig.SPEC, "placeable-common.toml");
        if (FMLEnvironment.getDist() == Dist.CLIENT) {
            PlaceableClientConfig.register(modContainer);
        }
        // Most behavior is implemented via Mixins.
        LOGGER.info("Placeable loaded");
    }

    private static ModConfig.Type resolveLocalConfigType() {
        try {
            return ModConfig.Type.valueOf("LOCAL");
        } catch (IllegalArgumentException ignored) {
            // NeoForge 26.1, 26.2, and early 26.3 still call this COMMON.
            return ModConfig.Type.valueOf("COMMON");
        }
    }

    public static boolean isValidFloor(BlockState plant, LevelReader world, BlockPos pos) {
        // Avoid force-loading chunks during survival checks.
        // In 1.21.x, LevelReader does not expose getChunk(BlockPos), so use the lightweight loaded-area checks.
        BlockPos below = pos.below();
        if (!world.hasChunkAt(below)) {
            return false;
        }
        return isValidFloor(plant, world.getBlockState(below), world, below);
    }

    public static boolean isValidFloor(BlockState plant, BlockState floor, BlockGetter world, BlockPos pos) {
        boolean worldgen = isWorldgenCheck(world);
        if (PlaceableConfig.shouldSkipExpandedWorldgenPlacement(worldgen)) {
            return false;
        }

        if (PlaceableConfig.isBlacklistedFloor(floor, worldgen)) {
            return false;
        }

        // Terrain slabs inherit their source block's expanded-placement blacklist rules.
        // Native slab behavior is untouched: false here merely declines our extra allowance.
        BlockState base = TerrainSlabsCompat.baseState(floor);
        if (base != null && (PlaceableConfig.isBlacklistedFloor(base, worldgen)
                || !TerrainSlabsCompat.allowsPlacement(plant, floor, world, pos))) {
            return false;
        }

        boolean standardSupport = base == null
                ? Block.canSupportRigidBlock(world, pos) || floor.is(BlockTags.LEAVES) || floor.is(Blocks.DIRT_PATH)
                : base.isFaceSturdy(world, pos, Direction.UP, SupportType.RIGID)
                        || base.is(BlockTags.LEAVES) || base.is(Blocks.DIRT_PATH);
        return standardSupport || (!worldgen
                && PlaceableConfig.isAdditionalSupport(floor)
                && !AzaleaGrowthSupport.isCheckingSupport(plant, world, pos));
    }

    public static boolean shouldSkipExpandedPlacement(BlockState plant, BlockGetter world) {
        boolean worldgen = isWorldgenCheck(world);
        return PlaceableConfig.shouldSkipExpandedWorldgenPlacement(worldgen)
                || PlaceableConfig.isBlacklistedPlant(plant, worldgen);
    }

    public static boolean shouldSkipExpandedPlacement(BlockGetter world) {
        return PlaceableConfig.shouldSkipExpandedWorldgenPlacement(isWorldgenCheck(world));
    }

    private static boolean isWorldgenCheck(BlockGetter world) {
        return world instanceof WorldGenRegion;
    }
}
