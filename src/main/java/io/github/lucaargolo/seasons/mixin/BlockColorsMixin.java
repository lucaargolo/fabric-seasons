package io.github.lucaargolo.seasons.mixin;

import io.github.lucaargolo.seasons.client.SeasonalTintSource;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Wraps the vanilla grass and leaf tint sources so their colors follow the season.
 */
@Mixin(BlockColors.class)
public class BlockColorsMixin {

    @Inject(method = "createDefault", at = @At("RETURN"))
    private static void addSeasonalTints(CallbackInfoReturnable<BlockColors> cir) {
        BlockColors colors = cir.getReturnValue();
        for (Block block : List.of(
            Blocks.LARGE_FERN, Blocks.TALL_GRASS, Blocks.FERN, Blocks.SHORT_GRASS, Blocks.POTTED_FERN, Blocks.BUSH,
            Blocks.GRASS_BLOCK, Blocks.PINK_PETALS, Blocks.WILDFLOWERS,
            Blocks.OAK_LEAVES, Blocks.JUNGLE_LEAVES, Blocks.ACACIA_LEAVES, Blocks.DARK_OAK_LEAVES, Blocks.VINE, Blocks.MANGROVE_LEAVES,
            Blocks.SPRUCE_LEAVES, Blocks.BIRCH_LEAVES
        )) {
            List<BlockTintSource> layers = colors.getTintSources(block.defaultBlockState());
            if (!layers.isEmpty()) {
                colors.register(layers.stream().<BlockTintSource>map(layer -> new SeasonalTintSource(block, layer)).toList(), block);
            }
        }
    }

}
