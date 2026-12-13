package io.github.lucaargolo.seasons.mixin;

import io.github.lucaargolo.seasons.FabricSeasons;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.feature.SnowAndFreezeFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Marks ice and snow placed by world generation as meltable, so it can melt in warm seasons.
 */
@Mixin(SnowAndFreezeFeature.class)
public class FreezeTopLayerFeatureMixin {

    @ModifyArg(method = "place", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/WorldGenLevel;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z", ordinal = 0), index = 0)
    private BlockPos setMeltableIce(BlockPos icePos) {
        FabricSeasons.setMeltable(icePos);
        return icePos;
    }

    @ModifyArg(method = "place", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/WorldGenLevel;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z", ordinal = 1), index = 0)
    private BlockPos setMeltableSnow(BlockPos snowPos) {
        FabricSeasons.setMeltable(snowPos);
        return snowPos;
    }

}
