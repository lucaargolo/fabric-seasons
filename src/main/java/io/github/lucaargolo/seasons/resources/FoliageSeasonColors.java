package io.github.lucaargolo.seasons.resources;

import com.google.gson.JsonParser;
import io.github.lucaargolo.seasons.FabricSeasons;
import io.github.lucaargolo.seasons.utils.Season;
import io.github.lucaargolo.seasons.utils.SeasonColor;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.client.resources.LegacyStuffWrapper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.biome.Biome;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Optional;

import static io.github.lucaargolo.seasons.FabricSeasons.MOD_NAME;

public class FoliageSeasonColors implements ResourceManagerReloadListener {

    private static final Identifier SPRING_FOLIAGE_COLORMAP = FabricSeasons.identifier("textures/colormap/spring_foliage.png");
    private static final Identifier SUMMER_FOLIAGE_COLORMAP = FabricSeasons.identifier("textures/colormap/summer_foliage.png");
    private static final Identifier FALL_FOLIAGE_COLORMAP = FabricSeasons.identifier("textures/colormap/fall_foliage.png");
    private static final Identifier WINTER_FOLIAGE_COLORMAP = FabricSeasons.identifier("textures/colormap/winter_foliage.png");

    private static int[] springColorMap = new int[65536];
    private static int[] summerColorMap = new int[65536];
    private static int[] fallColorMap = new int[65536];
    private static int[] winterColorMap = new int[65536];

    private static SeasonColor minecraftDefaultFoliage = new SeasonColor(0x48B518, 0x4CE00B, 0xD2CF1E, 0xC6DFB6);
    private static SeasonColor minecraftSpruceFoliage = new SeasonColor(0x619961, 0x619961, 0x619961, 0x619961);
    private static SeasonColor minecraftBirchFoliage = new SeasonColor(0x80A755, 0x81B844, 0xD66800, 0x665026);

    private static final HashMap<Identifier, SeasonColor> foliageColorMap = new HashMap<>();

    public static Optional<Integer> getSeasonFoliageColor(Biome biome, Identifier biomeIdentifier, Season season) {
        Optional<SeasonColor> colors;
        if(foliageColorMap.containsKey(biomeIdentifier)) {
            colors = Optional.of(foliageColorMap.get(biomeIdentifier));
        }else{
            colors = Optional.empty();
        }
        return colors.map(seasonColor -> seasonColor.getColor(season));
    }

    public static int getColor(Season season, double temperature, double humidity) {
        humidity *= temperature;
        int i = (int)((1.0D - temperature) * 255.0D);
        int j = (int)((1.0D - humidity) * 255.0D);
        return switch (season) {
            case SPRING -> springColorMap[j << 8 | i];
            case SUMMER -> summerColorMap[j << 8 | i];
            case FALL -> fallColorMap[j << 8 | i];
            case WINTER -> winterColorMap[j << 8 | i];
        };
    }


    public static int getSpruceColor(Season season) {
        return minecraftSpruceFoliage.getColor(season);
    }

    public static int getBirchColor(Season season) {
        return minecraftBirchFoliage.getColor(season);
    }

    public static int getDefaultColor(Season season) {
        return minecraftDefaultFoliage.getColor(season);
    }
    public Identifier getFabricId() {
        return FabricSeasons.identifier("foliage_season_colors");
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        try{
            Resource spruceFoliage = manager.getResource(FabricSeasons.identifier("hardcoded/foliage/spruce.json")).orElseThrow();
            minecraftSpruceFoliage = new SeasonColor(JsonParser.parseReader(new InputStreamReader(spruceFoliage.open(), StandardCharsets.UTF_8)));
            Resource birchFoliage = manager.getResource(FabricSeasons.identifier("hardcoded/foliage/birch.json")).orElseThrow();
            minecraftBirchFoliage = new SeasonColor(JsonParser.parseReader(new InputStreamReader(birchFoliage.open(), StandardCharsets.UTF_8)));
            Resource defaultFoliage = manager.getResource(FabricSeasons.identifier("hardcoded/foliage/default.json")).orElseThrow();
            minecraftDefaultFoliage = new SeasonColor(JsonParser.parseReader(new InputStreamReader(defaultFoliage.open(), StandardCharsets.UTF_8)));
        }catch (Exception e) {
            FabricSeasons.LOGGER.error("["+MOD_NAME+"] Failed to load hardcoded foliage colors", e);
        }
        foliageColorMap.clear();
        manager.listResources("seasons/foliage", id -> id.getPath().endsWith(".json")).forEach((id, resource) -> {
            String[] split = id.getPath().split("/");
            Identifier biomeIdentifier = Identifier.fromNamespaceAndPath(id.getNamespace(), split[split.length-1].replace(".json", ""));
            try {
                SeasonColor colors = new SeasonColor(JsonParser.parseReader(new InputStreamReader(resource.open(), StandardCharsets.UTF_8)));
                foliageColorMap.put(biomeIdentifier, colors);
            }catch(Exception e) {
                FabricSeasons.LOGGER.error("["+MOD_NAME+"] Failed to load biome foliage colors for: "+biomeIdentifier, e);
            }
        });
        if(!foliageColorMap.isEmpty()) {
            FabricSeasons.LOGGER.info("["+MOD_NAME+"] Successfully loaded "+foliageColorMap.size()+" custom foliage colors.");
        }
        try {
            springColorMap = LegacyStuffWrapper.getPixels(manager, SPRING_FOLIAGE_COLORMAP);
            summerColorMap = LegacyStuffWrapper.getPixels(manager, SUMMER_FOLIAGE_COLORMAP);
            fallColorMap = LegacyStuffWrapper.getPixels(manager, FALL_FOLIAGE_COLORMAP);
            winterColorMap = LegacyStuffWrapper.getPixels(manager, WINTER_FOLIAGE_COLORMAP);
        } catch (IOException e) {
            FabricSeasons.LOGGER.error("["+MOD_NAME+"] Failed to load foliage color texture", e);
        }
    }
}
