package it.bisumto.placeable.mixin;

import it.bisumto.placeable.AzaleaGrowthSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.AzaleaBlock;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AzaleaBlock.class)
public class AzaleaBonemealSourceMixin {
    @Inject(method = "performBonemeal", at = @At("HEAD"), cancellable = true)
    private void placeable$keepDecorative(ServerLevel world, RandomSource random, BlockPos pos, BlockState state,
                                          BonemealSource source, CallbackInfo ci) {
        if (AzaleaGrowthSupport.dependsOnAdditionalPlacement(state, world, pos)) {
            ci.cancel();
        }
    }
}
