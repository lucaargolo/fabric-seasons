package io.github.lucaargolo.seasons.mixin;

import io.github.lucaargolo.seasons.FabricSeasons;
import io.github.lucaargolo.seasons.utils.Meltable;
import net.minecraft.world.level.block.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SnowLayerBlock.class)
public abstract class SnowBlockMixin extends Block implements Meltable {

    public SnowBlockMixin(Properties settings) {
        super(settings);
    }


    @Inject(at = @At("HEAD"), method = "randomTick")
    public void randomTick(BlockState state, ServerLevel world, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (world.getBrightness(LightLayer.SKY, pos) > 0 && world.getBiome(pos).value().getTemperature(pos, world.getSeaLevel()) >= 0.15F && !FabricSeasons.getPlacedMeltablesState(world).isManuallyPlaced(pos)) {
            Block.dropResources(state, world, pos);
            BlockState replacedState = FabricSeasons.getReplacedMeltablesState(world).getReplaced(pos);
            if(replacedState != null) {
                if(replacedState.getProperties().contains(DoublePlantBlock.HALF) && replacedState.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.LOWER) {
                    BlockState replacedUpperState = replacedState.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER);
                    if(world.isUnobstructed(replacedState, pos, CollisionContext.empty()) && world.isUnobstructed(replacedUpperState, pos.above(), CollisionContext.empty())) {
                        world.setBlockAndUpdate(pos, replacedState);
                        world.setBlockAndUpdate(pos.above(), replacedUpperState);
                    }else{
                        world.removeBlock(pos, false);
                    }
                }else if(world.isUnobstructed(replacedState, pos, CollisionContext.empty())) {
                    world.setBlockAndUpdate(pos, replacedState);
                }else{
                    world.removeBlock(pos, false);
                }
            }else{
                world.removeBlock(pos, false);
            }
        }
    }

}
