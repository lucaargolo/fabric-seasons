package io.github.lucaargolo.seasons.client;

import io.github.lucaargolo.seasons.FabricSeasons;
import io.github.lucaargolo.seasons.resources.FoliageSeasonColors;
import io.github.lucaargolo.seasons.resources.GrassSeasonColors;
import io.github.lucaargolo.seasons.utils.Season;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.FoliageColor;
import net.minecraft.world.level.GrassColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.Set;

/**
 * Seasonal version of a vanilla tint source.
 * <p>
 * In the world, grass and most leaves already follow the season through the biome colors, so only
 * spruce and birch leaves, which vanilla tints with a constant, change there. Without a world
 * (inventory, item frames), the vanilla default grass and foliage colors are replaced with the
 * current season's defaults.
 */
public record SeasonalTintSource(Block block, BlockTintSource delegate) implements BlockTintSource {

    private boolean isConstantLeaves() {
        return block == Blocks.SPRUCE_LEAVES || block == Blocks.BIRCH_LEAVES;
    }

    private int constantLeavesColor(Season season) {
        return ARGB.opaque(block == Blocks.SPRUCE_LEAVES ? FoliageSeasonColors.getSpruceColor(season) : FoliageSeasonColors.getBirchColor(season));
    }

    @Override
    public int color(BlockState state) {
        Season season = FabricSeasons.getCurrentSeason();
        if (isConstantLeaves()) {
            return constantLeavesColor(season);
        }
        int color = delegate.color(state);
        if (color == GrassColor.getDefaultColor()) {
            return ARGB.opaque(GrassSeasonColors.getColor(season, 0.5D, 1.0D));
        }
        if (color == FoliageColor.FOLIAGE_DEFAULT) {
            return ARGB.opaque(FoliageSeasonColors.getDefaultColor(season));
        }
        return color;
    }

    @Override
    public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
        return isConstantLeaves() ? constantLeavesColor(FabricSeasons.getCurrentSeason()) : delegate.colorInWorld(state, level, pos);
    }

    @Override
    public int colorAsTerrainParticle(BlockState state, BlockAndTintGetter level, BlockPos pos) {
        return isConstantLeaves() ? constantLeavesColor(FabricSeasons.getCurrentSeason()) : delegate.colorAsTerrainParticle(state, level, pos);
    }

    @Override
    public Set<Property<?>> relevantProperties() {
        return delegate.relevantProperties();
    }
}
