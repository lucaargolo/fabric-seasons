package io.github.lucaargolo.seasons.client.model;

import io.github.lucaargolo.seasons.utils.Season;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * A model baker that hands out a season's version of every model with seasonal textures.
 * The seasonal version behaves like a child model whose only content is the seasonal texture map,
 * so geometry, ambient occlusion and transforms still come from the original model.
 */
public final class SeasonalModelBaker implements ModelBaker {

    private final ModelBaker delegate;
    private final SeasonalTextures textures;
    private final Season season;

    public SeasonalModelBaker(ModelBaker delegate, SeasonalTextures textures, Season season) {
        this.delegate = delegate;
        this.textures = textures;
        this.season = season;
    }

    @Override
    public ResolvedModel getModel(Identifier location) {
        ResolvedModel original = delegate.getModel(location);
        TextureSlots.Data seasonal = textures.get(location, season);
        return seasonal == null ? original : new SeasonalResolvedModel(location, original, seasonal, season);
    }

    @Override
    public BlockStateModelPart missingBlockModelPart() {
        return delegate.missingBlockModelPart();
    }

    @Override
    public MaterialBaker materials() {
        return delegate.materials();
    }

    @Override
    public ModelBaker.Interner interner() {
        return delegate.interner();
    }

    // The shared cache is keyed by the unbaked model only, so it would return the
    // unseasoned result. Compute every shared operation again for this season.
    @Override
    public <T> T compute(ModelBaker.SharedOperationKey<T> key) {
        return key.compute(this);
    }

    private record SeasonalResolvedModel(Identifier id, ResolvedModel parent, TextureSlots.Data seasonalSlots, Season season) implements ResolvedModel {

        @Override
        public UnbakedModel wrapped() {
            TextureSlots.Data slots = seasonalSlots;
            Identifier parentId = id;
            return new UnbakedModel() {
                @Override
                public TextureSlots.Data textureSlots() {
                    return slots;
                }

                @Override
                public @Nullable Identifier parent() {
                    return parentId;
                }
            };
        }

        @Override
        public String debugName() {
            return parent.debugName() + "[" + season.name().toLowerCase(java.util.Locale.ROOT) + "]";
        }
    }
}
