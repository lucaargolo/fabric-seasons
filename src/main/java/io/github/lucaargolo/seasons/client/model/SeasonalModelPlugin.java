package io.github.lucaargolo.seasons.client.model;

import net.fabricmc.fabric.api.client.model.loading.v1.PreparableModelLoadingPlugin;

import java.util.concurrent.CompletableFuture;

/**
 * Loads the seasonal texture maps on every resource reload and wraps the block and item models that use them.
 */
public final class SeasonalModelPlugin {

    private SeasonalModelPlugin() {
    }

    public static void register() {
        PreparableModelLoadingPlugin.register(
            (state, executor) -> CompletableFuture.supplyAsync(() -> SeasonalTextures.load(state.resourceManager()), executor),
            (textures, context) -> {
                context.modifyBlockModelOnLoad().register((model, ctx) -> SeasonalBlockStateModel.wrapIfSeasonal(model, textures));
                context.modifyItemModelBeforeBake().register((model, ctx) -> SeasonalItemModel.wrapIfSeasonal(model, textures));
            }
        );
    }
}
