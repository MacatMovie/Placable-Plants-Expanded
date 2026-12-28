package it.bisumto.placeable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;

public final class SaplingGrowthSupport {

    private static final ThreadLocal<BlockState> CHECKED_STATE = new ThreadLocal<>();

    private SaplingGrowthSupport() {
    }

    public static boolean canGrow(BlockState state, LevelReader world, BlockPos pos) {
        BlockState previous = CHECKED_STATE.get();
        CHECKED_STATE.set(state);
        try {
            // Keep the game and loader's survival rules, bypassing our expanded placement.
            return state.canSurvive(world, pos);
        } finally {
            if (previous == null) {
                CHECKED_STATE.remove();
            } else {
                CHECKED_STATE.set(previous);
            }
        }
    }

    public static boolean isCheckingSupport(BlockState state) {
        return CHECKED_STATE.get() == state;
    }
}
