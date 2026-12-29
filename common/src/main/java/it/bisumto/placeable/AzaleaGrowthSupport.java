package it.bisumto.placeable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;

public final class AzaleaGrowthSupport {
    private static final ThreadLocal<SupportCheck> CHECK = new ThreadLocal<>();

    private AzaleaGrowthSupport() {}

    public static boolean dependsOnAdditionalPlacement(BlockState state, LevelReader world, BlockPos pos) {
        if (!PlaceableConfig.hasAdditionalBlockPlacements()) {
            return false;
        }
        BlockPos floorPos = pos.below();
        if (!world.hasChunkAt(floorPos)
                || !PlaceableConfig.isAdditionalSupport(world.getBlockState(floorPos))
                || !state.canSurvive(world, pos)) {
            return false;
        }

        // Re-run survival with the extra support suppressed at this position.
        SupportCheck previous = CHECK.get();
        CHECK.set(new SupportCheck(state, world, floorPos));
        try {
            return !state.canSurvive(world, pos);
        } finally {
            if (previous == null) {
                CHECK.remove();
            } else {
                CHECK.set(previous);
            }
        }
    }

    static boolean isCheckingSupport(BlockState state, BlockGetter world, BlockPos floorPos) {
        SupportCheck check = CHECK.get();
        return check != null && check.state() == state && check.world() == world && check.floorPos().equals(floorPos);
    }

    private record SupportCheck(BlockState state, BlockGetter world, BlockPos floorPos) {}
}
