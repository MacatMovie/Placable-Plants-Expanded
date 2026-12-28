package it.bisumto.placeable.mixin;

import it.bisumto.placeable.Placeable;
import it.bisumto.placeable.PlaceableConfig;
import it.bisumto.placeable.SaplingGrowthSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BushBlock.class)
public class PlantBlockMixin {

    // PLACEABLE
    @Inject(method = "canSurvive", at = @At("HEAD"), cancellable = true)
    public void canPlantAnywhere(BlockState state, LevelReader world, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (Placeable.shouldSkipExpandedPlacement(state, world)) {
            return;
        }

        // Keep vanilla placement rules for crops and tree saplings.
        // BushBlock is the common parent for many plants, including CropBlock and SaplingBlock.
        Object self = this;
        if (self instanceof CropBlock || self instanceof NetherWartBlock || self instanceof SweetBerryBushBlock || self instanceof SaplingBlock) {
            if ((self instanceof SaplingBlock && SaplingGrowthSupport.isCheckingSupport(state))
                    || !PlaceableConfig.isAdditionalPlaceablePlant(state)) {
                return;
            }
        }
        if (Placeable.isValidFloor(state, world, pos))
            cir.setReturnValue(true);
    }

}
