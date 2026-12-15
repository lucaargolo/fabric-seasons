package io.github.lucaargolo.seasons.mixin;

import io.github.lucaargolo.seasons.FabricSeasons;
import io.github.lucaargolo.seasons.utils.Meltable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IceBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(IceBlock.class)
public abstract class IceBlockMixin extends Block implements Meltable {

    public IceBlockMixin(Properties settings) {
        super(settings);
    }

    @Shadow protected abstract void melt(BlockState state, Level world, BlockPos pos);

    @Inject(at = @At("HEAD"), method = "randomTick")
    public void randomTick(BlockState state, ServerLevel world, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (this == Blocks.ICE && world.getBrightness(LightLayer.SKY, pos) > 0 && world.getBiome(pos).value().getTemperature(pos, world.getSeaLevel()) >= 0.15F) {
            if(!FabricSeasons.getPlacedMeltablesState(world).isManuallyPlaced(pos)) {
                this.melt(state, world, pos);
            }else if(FabricSeasons.CONFIG.shouldIceNearWaterMelt()) {
                boolean nearWater = false;
                for(BlockPos nearPos : BlockPos.withinBoxByManhattanDistance(pos, 1, 1, 1)) {
                    if(world.getFluidState(nearPos).is(FluidTags.WATER)) {
                        nearWater = true;
                        break;
                    }
                }
                if(nearWater) {
                    this.melt(state, world, pos);
                }
            }
        }
    }

}
