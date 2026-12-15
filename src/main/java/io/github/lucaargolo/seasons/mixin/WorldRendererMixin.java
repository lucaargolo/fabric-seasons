package io.github.lucaargolo.seasons.mixin;

import io.github.lucaargolo.seasons.utils.ColorsCache;
import net.minecraft.client.renderer.extract.LevelExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelExtractor.class)
public class WorldRendererMixin {

    @Inject(at = @At("HEAD"), method = "allChanged()V")
    public void reload(CallbackInfo info) {
        ColorsCache.clearCache();
    }

}
