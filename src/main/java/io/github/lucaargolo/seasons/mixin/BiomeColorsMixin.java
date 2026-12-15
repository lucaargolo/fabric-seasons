package io.github.lucaargolo.seasons.mixin;

import io.github.lucaargolo.seasons.FabricSeasons;
import io.github.lucaargolo.seasons.mixed.BiomeMixed;
import io.github.lucaargolo.seasons.resources.FoliageSeasonColors;
import io.github.lucaargolo.seasons.utils.Season;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixes a second, warmer fall color into fall foliage using biome noise, so autumn forests are not one flat color.
 */
@Mixin(BiomeColors.class)
public class BiomeColorsMixin {

    @Shadow @Final @Mutable public static ColorResolver FOLIAGE_COLOR_RESOLVER;

    // The resolver is a lambda in 26.4, so wrap the field once the class is initialized.
    // ClientLevel keys its tint caches by this field, so it must be replaced before any level exists.
    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void wrapFoliageResolver(CallbackInfo ci) {
        ColorResolver original = FOLIAGE_COLOR_RESOLVER;
        FOLIAGE_COLOR_RESOLVER = (biome, x, z) -> enhanceFallColors(biome, x, z, original.getColor(biome, x, z));
    }

    @Unique
    @SuppressWarnings({"ConstantValue", "removal"})
    private static int enhanceFallColors(Biome biome, double x, double z, int color) {
        Season season = FabricSeasons.getCurrentSeason();
        if(season == Season.FALL && ((Object) biome) instanceof BiomeMixed mixed && mixed.getOriginalWeather() != null) {
            double d = Math.clamp(mixed.getOriginalWeather().temperature(), 0.0F, 1.0F);
            double e = Math.clamp(mixed.getOriginalWeather().downfall(), 0.0F, 1.0F);
            int fallFoliageColor = FoliageSeasonColors.getColor(Season.FALL, d, e);
            if(color == fallFoliageColor) {
                double sample = Biome.BIOME_INFO_NOISE.get(x * 0.0225, z * 0.0225);
                return sample < 0.25 ? fallFoliageColor : FoliageSeasonColors.getColor(Season.FALL, 0.85, 0.9);
            }
        }
        return color;
    }

}
