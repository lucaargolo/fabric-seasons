package io.github.lucaargolo.seasons.mixed;

import net.minecraft.world.level.biome.Biome;

public interface BiomeMixed {

    Biome.ClimateSettings getOriginalWeather();

    void setOriginalWeather(Biome.ClimateSettings originalWeather);


}
