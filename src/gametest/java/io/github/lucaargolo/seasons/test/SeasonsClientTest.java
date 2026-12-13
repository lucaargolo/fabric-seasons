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

    @Override
    public void runTest(ClientGameTestContext context) {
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

            sp.getServer().runCommand("season query");
            sp.getServer().runCommand("season skip");
            context.waitTicks(5);
            Season afterSkip = context.computeOnClient(mc -> FabricSeasons.getCurrentSeason(mc.level));
            check(afterSkip == Season.SPRING, "/season skip moves from winter to spring");
        }
    }

    private static List<String> translationKeys(List<Component> lines) {
        return lines.stream()
            .map(Component::getContents)
            .filter(TranslatableContents.class::isInstance)
            .map(c -> ((TranslatableContents) c).getKey())
            .toList();
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            throw new AssertionError("Failed: " + what);
        }
        System.out.println("[seasons-test] ok: " + what);
    }
}
