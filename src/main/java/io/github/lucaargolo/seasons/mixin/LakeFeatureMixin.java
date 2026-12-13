package io.github.lucaargolo.seasons.mixin;

import io.github.lucaargolo.seasons.FabricSeasons;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.feature.LakeFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Marks the ice that frozen lakes generate with as meltable.
 */
@Mixin(LakeFeature.class)
public class LakeFeatureMixin {

    // The third setBlock call in place() is the one that freezes the lake surface.
    @ModifyArg(method = "place", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/WorldGenLevel;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z", ordinal = 2), index = 0)
    private BlockPos setMeltableIce(BlockPos icePos) {
        FabricSeasons.setMeltable(icePos);
        return icePos;
    }

}
