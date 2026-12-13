package io.github.lucaargolo.seasons.client.model;

import com.mojang.serialization.MapCodec;
import io.github.lucaargolo.seasons.FabricSeasons;
import io.github.lucaargolo.seasons.utils.Season;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/**
 * An item model that uses the current season's baked model, so items of seasonal blocks match the world.
 */
public record SeasonalItemModel(ItemModel base, Map<Season, ItemModel> seasonal) implements ItemModel {

    @Override
    public void update(ItemStackRenderState output, ItemStack item, ItemModelResolver resolver, ItemDisplayContext displayContext, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        ItemModel model = seasonal.get(FabricSeasons.getCurrentSeason());
        (model != null ? model : base).update(output, item, resolver, displayContext, level, owner, seed);
    }

    /**
     * Wraps an unbaked item model whose block models have seasonal textures. Other models are returned unchanged.
     */
    public static ItemModel.Unbaked wrapIfSeasonal(ItemModel.Unbaked model, SeasonalTextures textures) {
        if (textures.isEmpty()) {
            return model;
        }
        Set<Season> seasons = textures.seasonsFor(SeasonalBlockStateModel.dependencies(model));
        return seasons.isEmpty() ? model : new Unbaked(model, textures, seasons);
    }

    private record Unbaked(ItemModel.Unbaked delegate, SeasonalTextures textures, Set<Season> seasons) implements ItemModel.Unbaked {

        @Override
        public MapCodec<? extends ItemModel.Unbaked> type() {
            return delegate.type();
        }

        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver) {
            delegate.resolveDependencies(resolver);
        }

        @Override
        public ItemModel bake(ItemModel.BakingContext context, Matrix4fc transformation) {
            ItemModel base = delegate.bake(context, transformation);
            Map<Season, ItemModel> seasonal = new EnumMap<>(Season.class);
            for (Season season : seasons) {
                ItemModel.BakingContext seasonalContext = new ItemModel.BakingContext(
                    new SeasonalModelBaker(context.blockModelBaker(), textures, season),
                    context.entityModelSet(),
                    context.sprites(),
                    context.playerSkinRenderCache(),
                    context.missingItemModel(),
                    context.contextSwapper()
                );
                seasonal.put(season, delegate.bake(seasonalContext, transformation));
            }
            return new SeasonalItemModel(base, seasonal);
        }
    }
}
