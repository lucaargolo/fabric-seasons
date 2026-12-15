package io.github.lucaargolo.seasons;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import io.github.lucaargolo.seasons.commands.SeasonCommand;
import io.github.lucaargolo.seasons.mixed.BiomeMixed;
import io.github.lucaargolo.seasons.payload.ConfigSyncPacket;
import io.github.lucaargolo.seasons.payload.UpdateCropsPaycket;
import io.github.lucaargolo.seasons.resources.CropConfigs;
import io.github.lucaargolo.seasons.utils.GreenhouseCache;
import io.github.lucaargolo.seasons.utils.ModConfig;
import io.github.lucaargolo.seasons.utils.PlacedMeltablesState;
import io.github.lucaargolo.seasons.utils.ReplacedMeltablesState;
import io.github.lucaargolo.seasons.utils.Season;
import io.github.lucaargolo.seasons.utils.SeasonalFertilizable;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.PackType;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.SavedDataStorage;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;

public class FabricSeasons implements ModInitializer {

    // Written by worldgen worker threads and cleared on the server thread, so it must be synchronized.
    private static final LongSet temporaryMeltableCache = LongSets.synchronize(new LongOpenHashSet());
    public static final String MOD_ID = "seasons";
    public static final String MOD_NAME = "Fabric Seasons";

    public static final Logger LOGGER = LogManager.getLogger(MOD_NAME);

    public static ModConfig CONFIG;

    public static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static HashMap<Item, Block> SEEDS_MAP = new HashMap<>();

    @Override
    public void onInitialize() {
        Path configPath = FabricLoader.getInstance().getConfigDir();
        File configFile = new File(configPath + File.separator + "seasons.json");

        LOGGER.info("[" + MOD_NAME + "] Trying to read config file...");
        try {
            if (configFile.createNewFile()) {
                LOGGER.info("[" + MOD_NAME + "] No config file found, creating a new one...");
                String json = GSON.toJson(JsonParser.parseString(GSON.toJson(new ModConfig())));
                try (PrintWriter out = new PrintWriter(configFile)) {
                    out.println(json);
                }
                CONFIG = new ModConfig();
                LOGGER.info("[" + MOD_NAME + "] Successfully created default config file.");
            } else {
                LOGGER.info("[" + MOD_NAME + "] A config file was found, loading it..");
                CONFIG = GSON.fromJson(new String(Files.readAllBytes(configFile.toPath())), ModConfig.class);
                if (CONFIG == null) {
                    throw new NullPointerException("[" + MOD_NAME + "] The config file was empty.");
                } else {
                    LOGGER.info("[" + MOD_NAME + "] Successfully loaded config file.");
                }
            }
        } catch (Exception exception) {
            LOGGER.error("[" + MOD_NAME + "] There was an error creating/loading the config file!", exception);
            CONFIG = new ModConfig();
            LOGGER.warn("[" + MOD_NAME + "] Defaulting to original config.");
        }

        CommandRegistrationCallback.EVENT.register((dispatcher, dedicated, ignored) -> SeasonCommand.register(dispatcher));

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            SEEDS_MAP.clear();
            BuiltInRegistries.ITEM.forEach(item -> {
                if (item instanceof BlockItem) {
                    Block block = ((BlockItem) item).getBlock();
                    if (block instanceof SeasonalFertilizable) {
                        FabricSeasons.SEEDS_MAP.put(item, ((BlockItem) item).getBlock());
                    }
                }
            });
        });

        PayloadTypeRegistry.clientboundPlay().register(UpdateCropsPaycket.ID, UpdateCropsPaycket.CODEC);
        ServerLifecycleEvents.SYNC_DATA_PACK_CONTENTS.register((player, joined) -> {
            ServerPlayNetworking.send(player, UpdateCropsPaycket.fromConfig(CropConfigs.getDefaultCropConfig(), CropConfigs.getCropConfigMap()));
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            GreenhouseCache.tick(server);
            temporaryMeltableCache.clear();
        });

        PayloadTypeRegistry.clientboundPlay().register(ConfigSyncPacket.ID, ConfigSyncPacket.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ConfigSyncPacket.ID, ConfigSyncPacket.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(ConfigSyncPacket.ID, (payload, context) -> {
            String configJson = GSON.toJson(JsonParser.parseString(GSON.toJson(CONFIG)));
            ServerPlayNetworking.send(context.player(), new ConfigSyncPacket(configJson));
        });

        ResourceLoader.get(PackType.SERVER_DATA).registerReloadListener(identifier("crop_configs"), new CropConfigs());
    }

    public static Identifier identifier(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    public static void setMeltable(BlockPos blockPos) {
        temporaryMeltableCache.add(blockPos.asLong());
    }

    public static boolean isMeltable(BlockPos blockPos) {
        return temporaryMeltableCache.contains(blockPos.asLong());
    }

    public static PlacedMeltablesState getPlacedMeltablesState(ServerLevel world) {
        return getSavedState(world, PlacedMeltablesState.TYPE, "seasons_placed_meltables");
    }

    public static ReplacedMeltablesState getReplacedMeltablesState(ServerLevel world) {
        return getSavedState(world, ReplacedMeltablesState.TYPE, "seasons_replaced_meltables");
    }

    private static <T extends SavedData> T getSavedState(ServerLevel world, SavedDataType<T> type, String legacyName) {
        SavedDataStorage storage = world.getDataStorage();
        T state = storage.get(type);
        if (state == null) {
            state = readLegacyState(world, type, legacyName);
            if (state == null) {
                state = type.constructor().get();
            }
            storage.set(type, state);
        }
        return state;
    }

    /**
     * Older versions named these files "seasons_*.dat" and kept them in the old dimension data folders.
     * The world upgrade in 26.x only moves vanilla files, so read the old file once and save it under the
     * new name. The old file is left in place.
     */
    private static <T extends SavedData> T readLegacyState(ServerLevel world, SavedDataType<T> type, String legacyName) {
        Path root = world.getServer().getWorldPath(LevelResource.ROOT).normalize();
        ResourceKey<Level> dimension = world.dimension();
        Path dataFolder;
        if (dimension == Level.OVERWORLD) {
            dataFolder = root.resolve("data");
        } else if (dimension == Level.NETHER) {
            dataFolder = root.resolve("DIM-1").resolve("data");
        } else if (dimension == Level.END) {
            dataFolder = root.resolve("DIM1").resolve("data");
        } else {
            dataFolder = DimensionType.getStorageFolder(dimension, root).resolve("data");
        }
        Path file = dataFolder.resolve(legacyName + ".dat");
        if (!Files.isRegularFile(file)) {
            return null;
        }
        try {
            CompoundTag tag = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
            T state = type.codec().parse(world.registryAccess().createSerializationContext(NbtOps.INSTANCE), tag.get("data"))
                    .resultOrPartial(error -> LOGGER.error("[" + MOD_NAME + "] Problem reading " + file + ": " + error))
                    .orElse(null);
            if (state != null) {
                LOGGER.info("[" + MOD_NAME + "] Imported " + file + " from an older world. The old file was kept.");
            }
            return state;
        } catch (Exception exception) {
            LOGGER.error("[" + MOD_NAME + "] Could not read " + file, exception);
            return null;
        }
    }

    /**
     * Seasons follow the overworld clock in every dimension, like the shared day time did before 26.1.
     */
    public static long getYearTime(Level world) {
        return world.getOverworldClockTime();
    }

    public static long getTimeToNextSeason(Level world) {
        long springLength = CONFIG.getSpringLength();
        long summerLength = CONFIG.getSummerLength();
        long fallLength = CONFIG.getFallLength();
        long winterLength = CONFIG.getWinterLength();
        ResourceKey<Level> dimension = world.dimension();
        if (CONFIG.isValidInDimension(dimension) && !CONFIG.isSeasonLocked()) {
            if(CONFIG.isSeasonTiedWithSystemTime()) {
                return getTimeToNextSystemSeason() * 24000;
            }

            Season currentSeason = getCurrentSeason(world);

            long[] seasonLengthArray = new long[]{springLength, summerLength,  fallLength, winterLength};
            Season[] seasonArray = new Season[]{Season.SPRING, Season.SUMMER,  Season.FALL, Season.WINTER};

            int startSeasonIndex = switch (CONFIG.getStartingSeason()) {
                case SPRING -> 0;
                case SUMMER -> 1;
                case FALL -> 2;
                case WINTER -> 3;
            };

            long season1LimitYTD = seasonLengthArray[startSeasonIndex];
            long season2LimitYTD = season1LimitYTD + seasonLengthArray[(startSeasonIndex + 1) % 4];
            long season3LimitYTD = season2LimitYTD + seasonLengthArray[(startSeasonIndex + 2) % 4];
            long yearLength = season3LimitYTD + seasonLengthArray[(startSeasonIndex + 3) % 4];
            long timeOfYear = getYearTime(world) % yearLength;

            if(currentSeason == seasonArray[startSeasonIndex]) {
                return season1LimitYTD - timeOfYear;
            } else if(currentSeason == seasonArray[(startSeasonIndex + 1) % 4]) {
                return season2LimitYTD - timeOfYear;
            } else if (currentSeason == seasonArray[(startSeasonIndex + 2) % 4]) {
                return season3LimitYTD - timeOfYear;
            } else if (currentSeason == seasonArray[(startSeasonIndex + 3) % 4]) {
                return yearLength - timeOfYear;
            }
        }
        return Long.MAX_VALUE;
    }

    public static Season getNextSeason(Level world, Season currentSeason) {
        ResourceKey<Level> dimension = world.dimension();
        if (CONFIG.isValidInDimension(dimension)) {
            if(CONFIG.isSeasonLocked()) {
                return CONFIG.getLockedSeason();
            }
            if(CONFIG.isSeasonTiedWithSystemTime()) {
                return getCurrentSystemSeason().getNext();
            }

            return switch (getCurrentSeason(world)) {
                case SPRING -> Season.SUMMER;
                case SUMMER -> Season.FALL;
                case FALL -> Season.WINTER;
                case WINTER -> Season.SPRING;
            };
        }
        return Season.SPRING;
    }

    public static Season getCurrentSeason(Level world) {
        long springLength = CONFIG.getSpringLength();
        long summerLength = CONFIG.getSummerLength();
        long fallLength = CONFIG.getFallLength();
        long winterLength = CONFIG.getWinterLength();
        ResourceKey<Level> dimension = world.dimension();
        if (CONFIG.isValidInDimension(dimension)) {
            if(CONFIG.isSeasonLocked()) {
                return CONFIG.getLockedSeason();
            }else if(CONFIG.isSeasonTiedWithSystemTime()) {
                return getCurrentSystemSeason();
            }else if(CONFIG.isValidStartingSeason() && springLength >= 0 && summerLength >= 0 && fallLength >= 0 && winterLength >= 0) {
                long[] seasonLengthArray = new long[]{springLength, summerLength, fallLength, winterLength};
                Season[] seasonArray = new Season[]{Season.SPRING, Season.SUMMER,  Season.FALL, Season.WINTER};

                int startSeasonIndex = switch (CONFIG.getStartingSeason()) {
                    case SPRING -> 0;
                    case SUMMER -> 1;
                    case FALL -> 2;
                    case WINTER -> 3;
                };

                long season1LimitYTD = seasonLengthArray[startSeasonIndex];
                long season2LimitYTD = season1LimitYTD + seasonLengthArray[(startSeasonIndex + 1) % 4];
                long season3LimitYTD = season2LimitYTD + seasonLengthArray[(startSeasonIndex + 2) % 4];
                long yearLength = season3LimitYTD + seasonLengthArray[(startSeasonIndex + 3) % 4];
                long timeOfYear = getYearTime(world) % yearLength;

                if(timeOfYear < season1LimitYTD) {
                    return seasonArray[startSeasonIndex];
                } else if(timeOfYear < season2LimitYTD) {
                    return seasonArray[(startSeasonIndex + 1) % 4];
                } else if (timeOfYear < season3LimitYTD) {
                    return seasonArray[(startSeasonIndex + 2) % 4];
                } else if (timeOfYear < yearLength) {
                    return seasonArray[(startSeasonIndex + 3) % 4];
                }
            }
        }
        return Season.SPRING;
    }

    @Environment(EnvType.CLIENT)
    public static Season getCurrentSeason() {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if(player != null && player.level() != null) {
            return getCurrentSeason(player.level());
        }
        return Season.SPRING;
    }

    private static long getTimeToNextSystemSeason() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime nextSeasonStart;

        Season currentSeason = getCurrentSystemSeason();
        if(CONFIG.isInNorthHemisphere()) {
            nextSeasonStart = switch (currentSeason) {
                case WINTER -> LocalDateTime.of(now.getYear(), 3, 20, 0, 0);
                case SPRING -> LocalDateTime.of(now.getYear(), 6, 21, 0, 0);
                case SUMMER -> LocalDateTime.of(now.getYear(), 9, 22, 0, 0);
                case FALL -> LocalDateTime.of(now.getYear(), 12, 21, 0, 0);
            };
        }else{
            nextSeasonStart = switch (currentSeason) {
                case SUMMER -> LocalDateTime.of(now.getYear(), 3, 20, 0, 0);
                case FALL -> LocalDateTime.of(now.getYear(), 6, 21, 0, 0);
                case WINTER -> LocalDateTime.of(now.getYear(), 9, 22, 0, 0);
                case SPRING -> LocalDateTime.of(now.getYear(), 12, 21, 0, 0);
            };
        }

        Duration timeToNextSeason = Duration.between(now, nextSeasonStart);
        return timeToNextSeason.toDays();
    }

    private static Season getCurrentSystemSeason() {
        LocalDateTime date = LocalDateTime.now();
        int m = date.getMonthValue();
        int d = date.getDayOfMonth();
        Season season;

        if (CONFIG.isInNorthHemisphere()) {
            if (m == 1 || m == 2 || m == 3)
                season = Season.WINTER;
            else if (m == 4 || m == 5 || m == 6)
                season = Season.SPRING;
            else if (m == 7 || m == 8 || m == 9)
                season = Season.SUMMER;
            else
                season = Season.FALL;

            if (m == 3 && d > 19)
                season = Season.SPRING;
            else if (m == 6 && d > 20)
                season = Season.SUMMER;
            else if (m == 9 && d > 21)
                season = Season.FALL;
            else if (m == 12 && d > 20)
                season = Season.WINTER;
        } else {
            if (m == 1 || m == 2 || m == 3)
                season = Season.SUMMER;
            else if (m == 4 || m == 5 || m == 6)
                season = Season.FALL;
            else if (m == 7 || m == 8 || m == 9)
                season = Season.WINTER;
            else
                season = Season.SPRING;

            if (m == 3 && d > 19)
                season = Season.FALL;
            else if (m == 6 && d > 20)
                season = Season.WINTER;
            else if (m == 9 && d > 21)
                season = Season.SPRING;
            else if (m == 12 && d > 20)
                season = Season.SUMMER;
        }

        return season;
    }

    private static final TagKey<Biome> IGNORED_CATEGORIES_TAG = TagKey.create(Registries.BIOME, FabricSeasons.identifier("ignored"));

    public static void injectBiomeTemperature(Holder<Biome> entry, Level world) {
        if(entry.is(IGNORED_CATEGORIES_TAG))
            return;

        // legacy, prefer use of tag where possible
        Biome biome = entry.value();
        Identifier biomeId = entry.unwrapKey().orElse(Biomes.PLAINS).identifier();
        if(!CONFIG.doTemperatureChanges(biomeId)) return;

        Biome.ClimateSettings currentWeather = biome.climateSettings;
        Biome.ClimateSettings originalWeather = ((BiomeMixed) (Object) biome).getOriginalWeather();
        if (originalWeather == null) {
            originalWeather = new Biome.ClimateSettings(currentWeather.hasPrecipitation(), currentWeather.temperature(), currentWeather.temperatureModifier(), currentWeather.downfall());
            ((BiomeMixed) (Object) biome).setOriginalWeather(originalWeather);
        }
        Season season = FabricSeasons.getCurrentSeason(world);

        SeasonWeather modifiedWeather = getSeasonWeather(season, biomeId, originalWeather.hasPrecipitation, originalWeather.temperature);
        currentWeather.hasPrecipitation = modifiedWeather.hasPrecipitation();
        currentWeather.temperature = modifiedWeather.temperature();
    }

    public record SeasonWeather(boolean hasPrecipitation, float temperature) {}

    public static SeasonWeather getSeasonWeather(Season season, Identifier biomeId, Boolean hasPrecipitation, float temp) {
        if(!CONFIG.doTemperatureChanges(biomeId)) {
            return new SeasonWeather(hasPrecipitation, temp);
        }
        if(CONFIG.isSnowForcedInBiome(biomeId) && season == Season.WINTER) {
            return new SeasonWeather(hasPrecipitation, 0.14f);
        }else if(temp <= -0.51) {
            //Permanently Frozen Biomes
            return switch (season) {
                case SPRING -> CONFIG.isFallAndSpringReversed() ? new SeasonWeather(hasPrecipitation, temp - 0.3f) : new SeasonWeather(hasPrecipitation, temp);
                case SUMMER -> new SeasonWeather(hasPrecipitation, temp + 0.84f);
                case WINTER -> new SeasonWeather(hasPrecipitation, temp - 0.7f);
                case FALL -> CONFIG.isFallAndSpringReversed() ? new SeasonWeather(hasPrecipitation, temp) : new SeasonWeather(hasPrecipitation, temp - 0.3f);
            };
        }else if(temp <= 0.15) {
            //Usually Frozen Biomes
            return switch (season) {
                case SPRING -> CONFIG.isFallAndSpringReversed() ? new SeasonWeather(hasPrecipitation, temp - 0.25f) : new SeasonWeather(hasPrecipitation, temp);
                case SUMMER -> new SeasonWeather(hasPrecipitation, temp + (CONFIG.shouldSnowyBiomesMeltInSummer() ? 0.66f : 0f));
                case WINTER -> new SeasonWeather(hasPrecipitation, temp - 0.75f);
                case FALL -> CONFIG.isFallAndSpringReversed() ? new SeasonWeather(hasPrecipitation, temp) : new SeasonWeather(hasPrecipitation, temp - 0.25f);
            };
        }else if(temp <= 0.49) {
            //Temparate Biomes
            return switch (season) {
                case SPRING -> CONFIG.isFallAndSpringReversed() ? new SeasonWeather(hasPrecipitation, temp - 0.16f) : new SeasonWeather(hasPrecipitation, temp);
                case SUMMER -> new SeasonWeather(hasPrecipitation, temp + 0.66f);
                case WINTER -> new SeasonWeather(hasPrecipitation, temp - 0.8f);
                case FALL  -> CONFIG.isFallAndSpringReversed() ? new SeasonWeather(hasPrecipitation, temp) : new SeasonWeather(hasPrecipitation, temp - 0.16f);
            };
        }else if(temp <= 0.79) {
            //Usually Ice Free Biomes
            return switch (season) {
                case SPRING -> CONFIG.isFallAndSpringReversed() ? new SeasonWeather(hasPrecipitation, temp - 0.34f) : new SeasonWeather(hasPrecipitation, temp);
                case SUMMER -> new SeasonWeather(hasPrecipitation, temp + 0.46f);
                case WINTER -> new SeasonWeather(hasPrecipitation, temp - 0.56f);
                case FALL -> CONFIG.isFallAndSpringReversed() ? new SeasonWeather(hasPrecipitation, temp) : new SeasonWeather(hasPrecipitation, temp - 0.34f);
            };
        }else{
            // Ice Free Biomes
            return switch (season) {
                case SPRING -> CONFIG.isFallAndSpringReversed() ? new SeasonWeather(hasPrecipitation, temp - 0.34f) : new SeasonWeather(hasPrecipitation, temp);
                case SUMMER -> new SeasonWeather(hasPrecipitation, temp + 0.4f);
                case WINTER -> new SeasonWeather(true, temp - 0.64f);
                case FALL -> CONFIG.isFallAndSpringReversed() ? new SeasonWeather(hasPrecipitation, temp) : new SeasonWeather(hasPrecipitation, temp - 0.34f);
            };
        }
    }

}
