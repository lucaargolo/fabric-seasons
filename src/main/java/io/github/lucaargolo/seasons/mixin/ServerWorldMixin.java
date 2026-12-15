package io.github.lucaargolo.seasons.mixin;

import io.github.lucaargolo.seasons.FabricSeasons;
import io.github.lucaargolo.seasons.utils.Meltable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Tracks ice and snow that weather places, so it melts when the season warms up,
 * and lets snowfall replace vegetation.
 */
@Mixin(ServerLevel.class)
public abstract class ServerWorldMixin {

    // tickPrecipitation calls setBlockAndUpdate three times: freezing water into ice,
    // adding a snow layer, and placing a new snow layer.
    @ModifyArg(method = "tickPrecipitation", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z", ordinal = 0), index = 0)
    private BlockPos setMeltableIce(BlockPos icePos) {
        FabricSeasons.setMeltable(icePos);
        return icePos;
    }

    @ModifyArg(method = "tickPrecipitation", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z", ordinal = 1), index = 0)
    private BlockPos setMeltableLayeredSnow(BlockPos snowPos) {
        FabricSeasons.setMeltable(snowPos);
        return snowPos;
    }

    @ModifyArg(method = "tickPrecipitation", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z", ordinal = 2), index = 0)
    private BlockPos setMeltableSnow(BlockPos snowPos) {
        FabricSeasons.setMeltable(snowPos);
        return snowPos;
    }

    // handlePrecipitation receives the block below the precipitation height, so the snow position is one above it.
    @ModifyArg(method = "tickPrecipitation", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;handlePrecipitation(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/biome/Biome$Precipitation;)V"), index = 2)
    private BlockPos setReplacedMeltable(BlockPos belowPos) {
        if (FabricSeasons.CONFIG.shouldSnowReplaceVegetation()) {
            ServerLevel level = (ServerLevel) (Object) this;
            BlockPos topPos = belowPos.above();
            Meltable.replaceBlockOnSnow(level, topPos, level.getBiome(topPos).value());
        }
        return belowPos;
    }

}
