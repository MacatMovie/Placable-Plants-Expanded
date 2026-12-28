package it.bisumto.placeable.mixin;

import it.bisumto.placeable.SaplingGrowthSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SaplingBlock.class)
public class SaplingBlockMixin {

    // Natural growth and bonemeal both advance the sapling through this method.
    @Inject(method = "advanceTree", at = @At("HEAD"), cancellable = true)
    private void placeable$advanceTreeMixin(ServerLevel world, BlockPos pos, BlockState state, RandomSource random, CallbackInfo ci) {
        if (!SaplingGrowthSupport.canGrow(state, world, pos)) {
            ci.cancel();
        }
    }
}
