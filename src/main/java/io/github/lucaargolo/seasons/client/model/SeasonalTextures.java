package io.github.lucaargolo.seasons.client.model;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.lucaargolo.seasons.FabricSeasons;
import io.github.lucaargolo.seasons.utils.Season;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.Reader;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import static io.github.lucaargolo.seasons.FabricSeasons.MOD_NAME;

/**
 * Seasonal texture overrides read from {@code assets/<namespace>/seasons/models/<model path>.json}.
 * Each file has a {@code textures} object with one texture map per season, which replaces
 * the matching texture slots of the model {@code <namespace>:<model path>} during that season.
 */
public final class SeasonalTextures {

    public static final SeasonalTextures EMPTY = new SeasonalTextures(Map.of());

    private static final String DIRECTORY = "seasons/models";

    private final Map<Identifier, Map<Season, TextureSlots.Data>> overrides;

    private SeasonalTextures(Map<Identifier, Map<Season, TextureSlots.Data>> overrides) {
        this.overrides = overrides;
    }

    public static SeasonalTextures load(ResourceManager manager) {
        Map<Identifier, Map<Season, TextureSlots.Data>> overrides = new HashMap<>();
        manager.listResources(DIRECTORY, id -> id.getPath().endsWith(".json")).forEach((file, resource) -> {
            String path = file.getPath().substring(DIRECTORY.length() + 1, file.getPath().length() - ".json".length());
            Identifier modelId = Identifier.fromNamespaceAndPath(file.getNamespace(), path);
            try (Reader reader = resource.openAsReader()) {
                JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                if (!json.has("textures")) {
                    return;
                }
                JsonObject textures = json.getAsJsonObject("textures");
                Map<Season, TextureSlots.Data> perSeason = new EnumMap<>(Season.class);
                for (Season season : Season.values()) {
                    JsonElement seasonTextures = textures.get(season.name().toLowerCase(Locale.ROOT));
                    if (seasonTextures != null && seasonTextures.isJsonObject()) {
                        perSeason.put(season, TextureSlots.parseTextureMap(seasonTextures.getAsJsonObject()));
                    }
                }
                if (!perSeason.isEmpty()) {
                    overrides.put(modelId, perSeason);
                }
            } catch (Exception e) {
                FabricSeasons.LOGGER.error("[" + MOD_NAME + "] Failed loading season texture variants for " + modelId, e);
            }
        });
        if (!overrides.isEmpty()) {
            FabricSeasons.LOGGER.info("[" + MOD_NAME + "] Loaded seasonal textures for " + overrides.size() + " models.");
        }
        return new SeasonalTextures(Map.copyOf(overrides));
    }

    public TextureSlots.Data get(Identifier modelId, Season season) {
        Map<Season, TextureSlots.Data> perSeason = overrides.get(modelId);
        return perSeason == null ? null : perSeason.get(season);
    }

    public boolean isEmpty() {
        return overrides.isEmpty();
    }

    /**
     * Returns the seasons that change at least one of the given models.
     */
    public java.util.Set<Season> seasonsFor(Iterable<Identifier> modelIds) {
        java.util.EnumSet<Season> seasons = java.util.EnumSet.noneOf(Season.class);
        for (Identifier id : modelIds) {
            Map<Season, TextureSlots.Data> perSeason = overrides.get(id);
            if (perSeason != null) {
                seasons.addAll(perSeason.keySet());
            }
        }
        return seasons;
    }
}
