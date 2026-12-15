package io.github.lucaargolo.seasons;

import io.github.lucaargolo.seasons.client.SeedTooltip;
import io.github.lucaargolo.seasons.client.model.SeasonalModelPlugin;
import io.github.lucaargolo.seasons.commands.SeasonDebugCommand;
import io.github.lucaargolo.seasons.payload.ConfigSyncPacket;
import io.github.lucaargolo.seasons.payload.UpdateCropsPaycket;
import io.github.lucaargolo.seasons.resources.CropConfigs;
import io.github.lucaargolo.seasons.resources.FoliageSeasonColors;
import io.github.lucaargolo.seasons.resources.GrassSeasonColors;
import io.github.lucaargolo.seasons.utils.CompatWarnState;
import io.github.lucaargolo.seasons.utils.CropConfig;
import io.github.lucaargolo.seasons.utils.ModConfig;
import io.github.lucaargolo.seasons.utils.Season;
import io.github.lucaargolo.seasons.utils.SeasonalFertilizable;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import java.util.HashMap;
import java.util.Map;

import static io.github.lucaargolo.seasons.FabricSeasons.CONFIG;
import static io.github.lucaargolo.seasons.FabricSeasons.MOD_ID;
import static io.github.lucaargolo.seasons.FabricSeasons.MOD_NAME;

public class FabricSeasonsClient implements ClientModInitializer {

    private static boolean isServerConfig = false;
    private static ModConfig clientConfig = null;
    private static final Map<ResourceKey<Level>, Season> lastRenderedSeasonMap = new HashMap<>();


    @Override
    public void onInitializeClient() {
        clientConfig = FabricSeasons.CONFIG;
        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(FabricSeasons.identifier("grass_season_colors"), new GrassSeasonColors());
        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(FabricSeasons.identifier("foliage_season_colors"), new FoliageSeasonColors());
        SeasonalModelPlugin.register();
        SeedTooltip.register();
        
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            FabricSeasons.SEEDS_MAP.clear();
            BuiltInRegistries.ITEM.forEach(item -> {
                if (item instanceof BlockItem) {
                    Block block = ((BlockItem) item).getBlock();
                    if (block instanceof SeasonalFertilizable) {
                        FabricSeasons.SEEDS_MAP.put(item, ((BlockItem) item).getBlock());
                    }
                }
            });
        });
        
        ClientTickEvents.END_LEVEL_TICK.register((clientWorld) -> {
            if (FabricSeasons.getCurrentSeason(clientWorld) != lastRenderedSeasonMap.get(clientWorld.dimension())) {
                lastRenderedSeasonMap.put(clientWorld.dimension(), FabricSeasons.getCurrentSeason(clientWorld));
                Minecraft.getInstance().levelExtractor.allChanged();
            }
        });
        
        ClientPlayNetworking.registerGlobalReceiver(ConfigSyncPacket.ID, (payload, handler) -> {
            String configJson = payload.config();
            handler.client().execute(() -> {
                FabricSeasons.CONFIG = FabricSeasons.GSON.fromJson(configJson, ModConfig.class);
                isServerConfig = true;
                FabricSeasons.LOGGER.info("[" + MOD_NAME + "] Received dedicated server config.");
            });
        });
        
        ClientPlayNetworking.registerGlobalReceiver(UpdateCropsPaycket.ID, (payload, context) -> {
            CropConfig receivedConfig = payload.cropConfig();
            HashMap<Identifier, CropConfig> receivedMap = payload.cropConfigMap();
            
            context.client().execute(() -> {
                CropConfigs.receiveConfig(receivedConfig, receivedMap);
                FabricSeasons.LOGGER.info("[" + MOD_NAME + "] Received dedicated server crops.");
            });
        });
        
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            if (CONFIG.shouldNotifyCompat()) {
                CompatWarnState.join(client);
            }
            if (!client.hasSingleplayerServer()) {
                FabricSeasons.LOGGER.info("[" + MOD_NAME + "] Joined dedicated server, asking for config.");
                ClientPlayNetworking.send(new ConfigSyncPacket("request"));
            }
        });
        
        // Fabric can fire this on the network thread, while the render thread reads the config and crops.
        ClientPlayConnectionEvents.DISCONNECT.register(((handler, client) -> client.execute(() -> {
            CropConfigs.clear();
            if (isServerConfig && clientConfig != null) {
                FabricSeasons.LOGGER.info("[" + MOD_NAME + "] Left dedicated server, restoring config.");
                FabricSeasons.CONFIG = clientConfig;
                isServerConfig = false;
            }
        })));
        
        if (FabricLoader.getInstance().isDevelopmentEnvironment() || CONFIG.isDebugCommandEnabled()) {
            ClientCommandRegistrationCallback.EVENT.register((SeasonDebugCommand::register));
        }
        
        FabricLoader.getInstance().getModContainer(MOD_ID).ifPresent((container) -> {
            ResourceLoader.registerBuiltinPack(FabricSeasons.identifier("seasonal_lush_caves"), container, Component.literal("Seasonal Lush Caves"), PackActivationType.DEFAULT_ENABLED);
        });
    }
}
