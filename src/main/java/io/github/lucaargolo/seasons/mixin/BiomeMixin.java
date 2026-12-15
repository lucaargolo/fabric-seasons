package io.github.lucaargolo.seasons.mixin;

import io.github.lucaargolo.seasons.FabricSeasons;
import io.github.lucaargolo.seasons.mixed.BiomeMixed;
import io.github.lucaargolo.seasons.resources.FoliageSeasonColors;
import io.github.lucaargolo.seasons.resources.GrassSeasonColors;
import io.github.lucaargolo.seasons.utils.ColorsCache;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

@Mixin(Biome.class)
public abstract class BiomeMixin implements BiomeMixed {

    @Shadow @Final private Biome.ClimateSettings climateSettings;
    @Shadow @Final private BiomeSpecialEffects specialEffects;

    @Shadow protected abstract int getGrassColorFromTexture();

    @Shadow protected abstract int getFoliageColorFromTexture();

    private Biome.ClimateSettings originalWeather;

    @SuppressWarnings({"ConstantConditions", "removal", "OptionalAssignedToNull"})
    @Environment(EnvType.CLIENT)
    @Inject(at = @At("RETURN"), method = "getGrassColor", cancellable = true)
    public void getSeasonGrassColor(double x, double z, CallbackInfoReturnable<Integer> cir) {
        Biome biome = (Biome) ((Object) this);
        Optional<Integer> overridedColor;
        if(ColorsCache.hasGrassCache(biome)) {
            overridedColor = ColorsCache.getGrassCache(biome);
        }else {
            overridedColor = specialEffects.grassColorOverride();
            Level world = Minecraft.getInstance().level;
            if(world != null) {
                Identifier biomeIdentifier = world.registryAccess().lookupOrThrow(Registries.BIOME).getKey(biome);
                Optional<Integer> seasonGrassColor = GrassSeasonColors.getSeasonGrassColor(biome, biomeIdentifier, FabricSeasons.getCurrentSeason());
                if(seasonGrassColor.isPresent()) {
                    overridedColor = seasonGrassColor;
                }
            }
            ColorsCache.createGrassCache(biome, overridedColor);
        }
        if(specialEffects.grassColorModifier() == BiomeSpecialEffects.GrassColorModifier.SWAMP) {
            int swampColor1 = GrassSeasonColors.getSwampColor1(FabricSeasons.getCurrentSeason());
            int swampColor2 = GrassSeasonColors.getSwampColor2(FabricSeasons.getCurrentSeason());

            double d = Biome.BIOME_INFO_NOISE.get(x * 0.0225D, z * 0.0225D);
            cir.setReturnValue(d < -0.1D ? swampColor1 : swampColor2);
        }else if(overridedColor != null){
            Integer integer = overridedColor.orElseGet(this::getGrassColorFromTexture);
            cir.setReturnValue(specialEffects.grassColorModifier().modifyColor(x, z, integer));
        }
    }

    @SuppressWarnings({"ConstantConditions", "OptionalAssignedToNull"})
    @Environment(EnvType.CLIENT)
    @Inject(at = @At("RETURN"), method = "getFoliageColor", cancellable = true)
    public void getSeasonFoliageColor(CallbackInfoReturnable<Integer> cir) {
        Biome biome = (Biome) ((Object) this);
        Optional<Integer> overridedColor;
        if(ColorsCache.hasFoliageCache(biome)) {
            overridedColor = ColorsCache.getFoliageCache(biome);
        }else{
            overridedColor = specialEffects.foliageColorOverride();
            Level world = Minecraft.getInstance().level;
            if(world != null) {
                Identifier biomeIdentifier = world.registryAccess().lookupOrThrow(Registries.BIOME).getKey(biome);
                Optional<Integer> seasonFoliageColor = FoliageSeasonColors.getSeasonFoliageColor(biome, biomeIdentifier, FabricSeasons.getCurrentSeason());
                if(seasonFoliageColor.isPresent()) {
                    overridedColor = seasonFoliageColor;
                }
            }
            ColorsCache.createFoliageCache(biome, overridedColor);
        }
        if(overridedColor != null) {
            Integer integer = overridedColor.orElseGet(this::getFoliageColorFromTexture);
            cir.setReturnValue(integer);
        }
    }

    @Environment(EnvType.CLIENT)
    @Inject(at = @At("HEAD"), method = "getFoliageColorFromTexture", cancellable = true)
    public void getSeasonDefaultFolliageColor(CallbackInfoReturnable<Integer> cir) {
        if(this.originalWeather != null) {
            double originalTemperature = Math.clamp(this.originalWeather.temperature(), 0.0F, 1.0F);
            double originalDownfall = Math.clamp(this.originalWeather.downfall(), 0.0F, 1.0F);
            cir.setReturnValue(FoliageSeasonColors.getColor(FabricSeasons.getCurrentSeason(), originalTemperature, originalDownfall));
        }else{
            double temperature = Math.clamp(this.climateSettings.temperature(), 0.0F, 1.0F);
            double downfall = Math.clamp(this.climateSettings.downfall(), 0.0F, 1.0F);
            cir.setReturnValue(FoliageSeasonColors.getColor(FabricSeasons.getCurrentSeason(), temperature, downfall));
        }
    }

    @Environment(EnvType.CLIENT)
    @Inject(at = @At("HEAD"), method = "getGrassColorFromTexture", cancellable = true)
    public void getSeasonDefaultGrassColor(CallbackInfoReturnable<Integer> cir) {
        if(this.originalWeather != null) {
            double d = Math.clamp(this.originalWeather.temperature(), 0.0F, 1.0F);
            double e = Math.clamp(this.originalWeather.downfall(), 0.0F, 1.0F);
            cir.setReturnValue(GrassSeasonColors.getColor(FabricSeasons.getCurrentSeason(), d, e));
        }else{
            double d = Math.clamp(this.climateSettings.temperature(), 0.0F, 1.0F);
            double e = Math.clamp(this.climateSettings.downfall(), 0.0F, 1.0F);
            cir.setReturnValue(GrassSeasonColors.getColor(FabricSeasons.getCurrentSeason(), d, e));
        }
    }

    @Override
    public Biome.ClimateSettings getOriginalWeather() {
        return this.originalWeather;
    }

    @Override
    public void setOriginalWeather(Biome.ClimateSettings originalWeather) {
        this.originalWeather = originalWeather;
    }
}
