package io.github.lucaargolo.seasons.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.lucaargolo.seasons.FabricSeasons;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Keeps sugar cane alive when the water next to it freezes in winter.
 */
@Mixin(SugarCaneBlock.class)
public class SugarCaneBlockMixin {

    // The second BlockState.is(TagKey) check in canSurvive tests the blocks next to the block below the cane.
    @WrapOperation(method = "canSurvive", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/tags/TagKey;)Z", ordinal = 1))
    private boolean allowSugarCaneToGrowOnIce(BlockState neighbour, TagKey<Block> tag, Operation<Boolean> original) {
        return original.call(neighbour, tag) || (!FabricSeasons.CONFIG.shouldIceBreakSugarCane() && neighbour.is(Blocks.ICE));
    }

}
