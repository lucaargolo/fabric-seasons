package io.github.lucaargolo.seasons.client.model;

import io.github.lucaargolo.seasons.FabricSeasons;
import io.github.lucaargolo.seasons.utils.Season;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * A block state model that switches to the current season's baked model.
 * Chunks are rebuilt when the season changes, so the switch shows up in the world.
 */
public record SeasonalBlockStateModel(BlockStateModel base, Map<Season, BlockStateModel> seasonal) implements BlockStateModel {

    private BlockStateModel current() {
        BlockStateModel model = seasonal.get(FabricSeasons.getCurrentSeason());
        return model != null ? model : base;
    }

    @Override
    public void collectParts(RandomSource random, List<BlockStateModelPart> output) {
        current().collectParts(random, output);
    }

    @Override
    public Material.Baked particleMaterial() {
        return current().particleMaterial();
    }

    @Override
    public int materialFlags() {
        return current().materialFlags();
    }

    @Override
    public boolean hasMaterialFlag(int flag) {
        return current().hasMaterialFlag(flag);
    }

    @Override
    public boolean hasMaterialFlag(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, int flag) {
        return current().hasMaterialFlag(level, pos, state, random, flag);
    }

    @Override
    public void emitQuads(QuadEmitter emitter, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, Predicate<@Nullable Direction> cullTest) {
        current().emitQuads(emitter, level, pos, state, random, cullTest);
    }

    @Override
    public @Nullable Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        Object key = current().createGeometryKey(level, pos, state, random);
        return key == null ? null : List.of(FabricSeasons.getCurrentSeason(), key);
    }

    @Override
    public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        return current().particleMaterial(level, pos, state);
    }

    @Override
    public int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        return current().materialFlags(level, pos, state, random);
    }

    /**
     * Wraps a block state root whose models have seasonal textures. Other roots are returned unchanged.
     */
    public static BlockStateModel.UnbakedRoot wrapIfSeasonal(BlockStateModel.UnbakedRoot root, SeasonalTextures textures) {
        if (textures.isEmpty()) {
            return root;
        }
        Set<Season> seasons = textures.seasonsFor(dependencies(root));
        return seasons.isEmpty() ? root : new UnbakedRoot(root, textures, seasons);
    }

    static List<Identifier> dependencies(ResolvableModel model) {
        List<Identifier> ids = new ArrayList<>();
        model.resolveDependencies(ids::add);
        return ids;
    }

    private record UnbakedRoot(BlockStateModel.UnbakedRoot delegate, SeasonalTextures textures, Set<Season> seasons) implements BlockStateModel.UnbakedRoot {

        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver) {
            delegate.resolveDependencies(resolver);
        }

        @Override
        public BlockStateModel bake(BlockState blockState, ModelBaker modelBakery) {
            BlockStateModel base = delegate.bake(blockState, modelBakery);
            Map<Season, BlockStateModel> seasonal = new EnumMap<>(Season.class);
            for (Season season : seasons) {
                seasonal.put(season, delegate.bake(blockState, new SeasonalModelBaker(modelBakery, textures, season)));
            }
            return new SeasonalBlockStateModel(base, seasonal);
        }

        @Override
        public Object visualEqualityGroup(BlockState blockState) {
            return delegate.visualEqualityGroup(blockState);
        }
    }
}
