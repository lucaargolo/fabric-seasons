package io.github.lucaargolo.seasons.test;

import io.github.lucaargolo.seasons.FabricSeasons;
import io.github.lucaargolo.seasons.client.model.SeasonalBlockStateModel;
import io.github.lucaargolo.seasons.utils.Season;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Cycles through the four seasons in a small forest scene and checks that colors, models,
 * temperatures and tooltips follow the season. Saves one screenshot per season for review.
 */
public class SeasonsClientTest implements FabricClientGameTest {

    private static final BlockPos GRASS = new BlockPos(0, 100, 4);
    private static final BlockPos AZALEA = new BlockPos(1, 101, 4);
    private static final BlockPos DAPPLED = new BlockPos(40, 100, 4);
    private static final BlockPos CHERRY = new BlockPos(-40, 100, 4);
    // Palettes (spring, summer, fall, winter); fall in the dappled forest is its vanilla color.
    private static final int[] DAPPLED_GRASS = {0xB6AD45, 0xCD902F, 0xDF6827, 0x997451};
    private static final int[] DAPPLED_FOLIAGE = {0xC4B84F, 0xDDA83B, 0xE68E30, 0xA47B50};
    private static final int[] CHERRY_GRASS = {0xB6DB61, 0x96C653, 0xC6AD56, 0x969578};

    @Override
    public void runTest(ClientGameTestContext context) {
        String external = System.getenv("SEASONS_TEST_SERVER");
        if (external != null && !external.isBlank()) {
            checkExternalServer(context, external);
            return;
        }
        try (TestSingleplayerContext sp = context.worldBuilder().adjustSettings(s -> s.setAllowCommands(true)).create()) {
            sp.getConnection().waitForChunksRender();
            sp.getServer().runCommand("gamemode creative @a");
            sp.getServer().runCommand("gamerule advance_time false");
            sp.getServer().runCommand("weather clear");
            sp.getServer().runCommand("fill -6 99 -2 6 99 10 grass_block");
            sp.getServer().runCommand("fill -6 100 -2 6 110 10 air");
            sp.getServer().runCommand("fillbiome -16 64 -16 16 128 16 minecraft:forest");
            sp.getServer().runCommand("setblock -3 100 4 oak_leaves[persistent=true]");
            sp.getServer().runCommand("setblock -2 100 4 spruce_leaves[persistent=true]");
            sp.getServer().runCommand("setblock -1 100 4 birch_leaves[persistent=true]");
            sp.getServer().runCommand("setblock 0 100 4 short_grass");
            sp.getServer().runCommand("setblock 1 100 4 moss_block");
            sp.getServer().runCommand("setblock 1 101 4 azalea");
            sp.getServer().runCommand("setblock 2 100 4 fern");
            sp.getServer().runCommand("fillbiome 32 64 -8 48 128 16 minecraft:dappled_forest");
            sp.getServer().runCommand("fillbiome -48 64 -8 -32 128 16 minecraft:cherry_grove");
            sp.getServer().runCommand("tp @p 0.5 101 -1.5 0 15");
            context.waitTicks(20);

            boolean azaleaIsSeasonal = context.computeOnClient(mc -> mc.getModelManager().getBlockStateModelSet().get(Blocks.AZALEA.defaultBlockState()) instanceof SeasonalBlockStateModel);
            check(azaleaIsSeasonal, "the seasonal lush caves pack wraps the azalea model");

            Map<Season, Integer> grass = new EnumMap<>(Season.class);
            Map<Season, Integer> foliage = new EnumMap<>(Season.class);
            Map<Season, Integer> birch = new EnumMap<>(Season.class);
            Map<Season, String> azaleaSprite = new EnumMap<>(Season.class);
            Map<Season, Float> temperature = new EnumMap<>(Season.class);

            for (Season season : Season.values()) {
                String name = season.name().toLowerCase(Locale.ROOT);
                sp.getServer().runCommand("season set " + name);
                context.waitTicks(10);
                sp.getConnection().waitForChunksRender();

                Season clientSeason = context.computeOnClient(mc -> FabricSeasons.getCurrentSeason(mc.level));
                check(clientSeason == season, "the client sees " + name + " after /season set " + name);

                grass.put(season, context.computeOnClient(mc -> BiomeColors.getAverageGrassColor(mc.level, GRASS)));
                foliage.put(season, context.computeOnClient(mc -> BiomeColors.getAverageFoliageColor(mc.level, GRASS)));
                birch.put(season, context.computeOnClient(mc -> {
                    BlockState state = Blocks.BIRCH_LEAVES.defaultBlockState();
                    return mc.getBlockColors().getTintSource(state, 0).colorInWorld(state, mc.level, GRASS);
                }));
                azaleaSprite.put(season, context.computeOnClient(mc -> mc.getModelManager().getBlockStateModelSet().get(Blocks.AZALEA.defaultBlockState()).particleMaterial().sprite().contents().name().toString()));
                temperature.put(season, sp.getServer().computeOnServer(server -> {
                    ServerLevel level = server.overworld();
                    Biome biome = level.getBiome(GRASS).value();
                    return biome.getBaseTemperature();
                }));
                int ordinal = season.ordinal();
                int dappledGrass = context.computeOnClient(mc -> BiomeColors.getAverageGrassColor(mc.level, DAPPLED)) & 0xFFFFFF;
                int dappledFoliage = context.computeOnClient(mc -> BiomeColors.getAverageFoliageColor(mc.level, DAPPLED)) & 0xFFFFFF;
                int cherryGrass = context.computeOnClient(mc -> BiomeColors.getAverageGrassColor(mc.level, CHERRY)) & 0xFFFFFF;
                System.out.printf("[seasons-test] %s dappled grass=%06X foliage=%06X cherry grass=%06X%n", name, dappledGrass, dappledFoliage, cherryGrass);
                check(dappledGrass == DAPPLED_GRASS[ordinal], "dappled forest grass uses its " + name + " color");
                check(dappledFoliage == DAPPLED_FOLIAGE[ordinal], "dappled forest foliage uses its " + name + " color");
                check(cherryGrass == CHERRY_GRASS[ordinal], "cherry grove grass uses its " + name + " color");
                System.out.printf("[seasons-test] %s grass=%06X foliage=%06X birch=%06X azalea=%s forest temperature=%.2f%n", name,
                    grass.get(season) & 0xFFFFFF, foliage.get(season) & 0xFFFFFF, birch.get(season) & 0xFFFFFF, azaleaSprite.get(season), temperature.get(season));
                context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
                context.waitTicks(2);
                context.takeScreenshot("seasons-" + name);
            }

            check(!grass.get(Season.SUMMER).equals(grass.get(Season.FALL)), "grass color changes from summer to fall");
            check(!foliage.get(Season.SUMMER).equals(foliage.get(Season.FALL)), "foliage color changes from summer to fall");
            check(!birch.get(Season.SPRING).equals(birch.get(Season.FALL)), "birch leaves change color in fall");
            check(azaleaSprite.get(Season.WINTER).contains("winter_azalea"), "azalea uses its winter texture in winter");
            check(!azaleaSprite.get(Season.SPRING).contains("winter"), "azalea uses its normal texture in spring");
            check(temperature.get(Season.WINTER) < 0.15F, "the forest is cold enough to snow in winter");
            check(temperature.get(Season.SUMMER) > temperature.get(Season.SPRING), "the forest is warmer in summer than in spring");

            sp.getServer().runCommand("season set winter");
            context.waitTicks(5);
            List<String> keys = context.computeOnClient(mc -> translationKeys(new ItemStack(Items.WHEAT_SEEDS).getTooltipLines(Item.TooltipContext.of(mc.level), mc.player, TooltipFlag.NORMAL)));
            System.out.println("[seasons-test] wheat seed tooltip keys in winter: " + keys);
            check(keys.stream().anyMatch(k -> k.startsWith("tooltip.seasons.")), "wheat seeds show their seasonal growth speed");

            // Snow may replace ground plants, but not leaves or cactus flowers that share vanilla's flower tag.
            Map<String, Boolean> snow = sp.getServer().computeOnServer(server -> {
                Map<String, Boolean> m = new java.util.TreeMap<>();
                for (var block : List.of(Blocks.LEAF_LITTER, Blocks.FIREFLY_BUSH, Blocks.BUSH, Blocks.SHORT_DRY_GRASS, Blocks.WILDFLOWERS, Blocks.POPPY, Blocks.SUNFLOWER, Blocks.OPEN_EYEBLOSSOM, Blocks.POPLAR_SAPLING,
                        Blocks.CHERRY_LEAVES, Blocks.FLOWERING_AZALEA_LEAVES, Blocks.CACTUS_FLOWER, Blocks.PALE_MOSS_CARPET, Blocks.PALE_HANGING_MOSS)) {
                    m.put(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).getPath(), block.defaultBlockState().is(io.github.lucaargolo.seasons.utils.Meltable.REPLACEABLE_BY_SNOW));
                }
                return m;
            });
            System.out.println("[seasons-test] replaceable by snow: " + snow);
            for (String plant : List.of("leaf_litter", "firefly_bush", "bush", "short_dry_grass", "wildflowers", "poppy", "sunflower", "open_eyeblossom", "poplar_sapling")) {
                check(snow.get(plant), plant + " can be covered by snow");
            }
            for (String plant : List.of("cherry_leaves", "flowering_azalea_leaves", "cactus_flower", "pale_moss_carpet", "pale_hanging_moss")) {
                check(!snow.get(plant), plant + " is never replaced by snow");
            }

            float poplarWinter = sp.getServer().computeOnServer(server -> io.github.lucaargolo.seasons.resources.CropConfigs.getSeasonCropMultiplier(net.minecraft.resources.Identifier.withDefaultNamespace("poplar_sapling"), Season.WINTER));
            float cherrySummer = sp.getServer().computeOnServer(server -> io.github.lucaargolo.seasons.resources.CropConfigs.getSeasonCropMultiplier(net.minecraft.resources.Identifier.withDefaultNamespace("cherry_sapling"), Season.SUMMER));
            float paleOakFall = sp.getServer().computeOnServer(server -> io.github.lucaargolo.seasons.resources.CropConfigs.getSeasonCropMultiplier(net.minecraft.resources.Identifier.withDefaultNamespace("pale_oak_sapling"), Season.FALL));
            System.out.printf("[seasons-test] poplar winter=%.2f cherry summer=%.2f pale oak fall=%.2f%n", poplarWinter, cherrySummer, paleOakFall);
            check(Math.abs(poplarWinter - 0.1F) < 1e-4 && Math.abs(cherrySummer - 0.9F) < 1e-4 && Math.abs(paleOakFall - 0.4F) < 1e-4, "the new saplings use their crop files");

            sp.getServer().runCommand("season query");
            sp.getServer().runCommand("season skip");
            context.waitTicks(5);
            Season afterSkip = context.computeOnClient(mc -> FabricSeasons.getCurrentSeason(mc.level));
            check(afterSkip == Season.SPRING, "/season skip moves from winter to spring");

            checkLegacyMeltables(context, sp);
        }
    }

    /**
     * Writes meltable files the way 1.21 saved them (old name, old dimension folder) and checks that
     * the mod imports them and saves them under the new name.
     */
    private static void checkLegacyMeltables(ClientGameTestContext context, TestSingleplayerContext sp) {
        BlockPos placed = new BlockPos(5, 70, -3);
        BlockPos replaced = new BlockPos(-7, 64, 12);
        Map<String, Boolean> result = sp.getServer().computeOnServer(server -> {
            Path root = server.getWorldPath(LevelResource.ROOT).normalize();
            try {
                CompoundTag placedData = new CompoundTag();
                placedData.put(Long.toString(ChunkPos.containing(placed).pack()), new LongArrayTag(new long[]{placed.asLong()}));
                writeLegacy(root.resolve("DIM1").resolve("data").resolve("seasons_placed_meltables.dat"), placedData);

                CompoundTag inner = new CompoundTag();
                inner.put(Long.toString(replaced.asLong()), BlockState.CODEC.encodeStart(NbtOps.INSTANCE, Blocks.FERN.defaultBlockState()).getOrThrow());
                CompoundTag replacedData = new CompoundTag();
                replacedData.put(Long.toString(ChunkPos.containing(replaced).pack()), inner);
                writeLegacy(root.resolve("DIM-1").resolve("data").resolve("seasons_replaced_meltables.dat"), replacedData);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            ServerLevel end = server.getLevel(Level.END);
            ServerLevel nether = server.getLevel(Level.NETHER);
            Map<String, Boolean> map = new java.util.HashMap<>();
            map.put("placed", FabricSeasons.getPlacedMeltablesState(end).isManuallyPlaced(placed));
            map.put("replaced", FabricSeasons.getReplacedMeltablesState(nether).getReplaced(replaced) == Blocks.FERN.defaultBlockState());
            return map;
        });
        check(result.get("placed"), "a 1.21 placed-meltables file in DIM1/data is imported");
        check(result.get("replaced"), "a 1.21 replaced-meltables file in DIM-1/data is imported");

        // The test command source lacks the owner permission that /save-all needs, so save directly.
        sp.getServer().runOnServer(server -> server.saveEverything(true, true, true));
        Path dimensions = sp.getServer().computeOnServer(server -> server.getWorldPath(LevelResource.ROOT).normalize().resolve("dimensions").resolve("minecraft"));
        // Saved data is written off the server thread, so give it a few seconds.
        boolean saved = false;
        for (int i = 0; i < 40 && !saved; i++) {
            context.waitTicks(5);
            saved = Files.isRegularFile(dimensions.resolve("the_end/data/seasons/placed_meltables.dat"))
                && Files.isRegularFile(dimensions.resolve("the_nether/data/seasons/replaced_meltables.dat"));
        }
        check(saved, "imported meltables are saved under the new names");
    }

    private static void writeLegacy(Path file, CompoundTag data) throws IOException {
        Files.createDirectories(file.getParent());
        CompoundTag tag = new CompoundTag();
        tag.put("data", data);
        tag.putInt("DataVersion", 3955);
        NbtIo.writeCompressed(tag, file);
    }

    private static List<String> translationKeys(List<Component> lines) {
        return lines.stream()
            .map(Component::getContents)
            .filter(TranslatableContents.class::isInstance)
            .map(c -> ((TranslatableContents) c).getKey())
            .toList();
    }

    /**
     * Joins a separately started dedicated server (./gradlew runServer) whose JVM has no client classes,
     * so server code that touches client classes would fail here. The server must list Player0 in ops.json.
     */
    private static void checkExternalServer(ClientGameTestContext context, String address) {
        System.out.println("[seasons-test] joining external server " + address);
        context.runOnClient(mc -> net.minecraft.client.gui.screens.ConnectScreen.startConnecting(new net.minecraft.client.gui.screens.TitleScreen(), mc,
            net.minecraft.client.multiplayer.resolver.ServerAddress.parseString(address),
            new net.minecraft.client.multiplayer.ServerData("Seasons test server", address, net.minecraft.client.multiplayer.ServerData.Type.OTHER), false, null));
        context.waitFor(mc -> mc.level != null && mc.player != null, 1200);
        context.waitFor(mc -> serverConfigActive(), 600);
        check(true, "the external server answered the config request");
        context.waitFor(mc -> !io.github.lucaargolo.seasons.resources.CropConfigs.getCropConfigMap().isEmpty(), 600);
        int crops = context.computeOnClient(mc -> io.github.lucaargolo.seasons.resources.CropConfigs.getCropConfigMap().size());
        System.out.println("[seasons-test] crop configs from the external server: " + crops);
        check(crops >= 18, "the external server sent its crop configs");
        for (Season season : new Season[] { Season.WINTER, Season.SUMMER }) {
            String name = season.name().toLowerCase(Locale.ROOT);
            context.runOnClient(mc -> mc.player.connection.sendCommand("season set " + name));
            context.waitFor(mc -> FabricSeasons.getCurrentSeason(mc.level) == season, 200);
            check(true, "the client sees " + name + " after /season set " + name + " on the external server");
        }
        context.waitTicks(40);
        // The pause menu's Disconnect button path: it closes the connection, then unloads the level.
        context.runOnClient(mc -> mc.disconnectFromWorld(net.minecraft.network.chat.Component.literal("Leaving the test server")));
        context.waitFor(mc -> mc.level == null, 600);
        context.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
        context.waitFor(mc -> !serverConfigActive(), 200);
        check(true, "leaving the server restores the client config");
        check(context.computeOnClient(mc -> io.github.lucaargolo.seasons.resources.CropConfigs.getCropConfigMap().isEmpty()), "leaving the server clears its crop configs");
    }

    private static boolean serverConfigActive() {
        try {
            java.lang.reflect.Field field = io.github.lucaargolo.seasons.FabricSeasonsClient.class.getDeclaredField("isServerConfig");
            field.setAccessible(true);
            return field.getBoolean(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            throw new AssertionError("Failed: " + what);
        }
        System.out.println("[seasons-test] ok: " + what);
    }
}
