package io.github.lucaargolo.seasons.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.lucaargolo.seasons.FabricSeasons;
import io.github.lucaargolo.seasons.resources.CropConfigs;
import io.github.lucaargolo.seasons.utils.Season;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

import java.util.List;

/**
 * Adds the seasonal growth speed of a crop to its seed tooltip.
 */
public final class SeedTooltip {

    private SeedTooltip() {
    }

    public static void register() {
        ItemTooltipCallback.EVENT.register(SeedTooltip::appendTooltip);
    }

    private static void appendTooltip(ItemStack stack, Item.TooltipContext context, TooltipFlag type, List<Component> tooltip) {
        if(FabricSeasons.CONFIG.isSeasonMessingCrops()) {
            Season season = FabricSeasons.getCurrentSeason();
            Item item = stack.getItem();
            Block block = FabricSeasons.SEEDS_MAP.getOrDefault(item, null);
            if (block != null) {


                Minecraft client = Minecraft.getInstance();
                KeyMapping sneakKey = client.options.keyShift;
                InputConstants.Key boundKey = sneakKey.key;
                Identifier cropIdentifier = BuiltInRegistries.BLOCK.getKey(block);
                float multiplier = CropConfigs.getSeasonCropMultiplier(cropIdentifier, season);
                // Key mappings are not updated while a screen is open, so read the raw keyboard state.
                boolean sneak = boundKey.getType() == InputConstants.Type.KEYBOARD ? InputConstants.isKeyDown(boundKey.getValue()) : sneakKey.isDown();
                if (multiplier == 0f) {
                    tooltip.add(Component.translatable("tooltip.seasons.not_grow").withStyle(ChatFormatting.RED));
                } else if (multiplier == 1.0f) {
                    tooltip.add(Component.translatable("tooltip.seasons.normal_grow").withStyle(ChatFormatting.GREEN));
                }
                if (sneak) {
                    if (multiplier != 0f && multiplier < 1.0f) {
                        tooltip.add(Component.translatable("tooltip.seasons.slowed_grow").withStyle(ChatFormatting.GOLD));
                    } else if (multiplier > 1.0f) {
                        tooltip.add(Component.translatable("tooltip.seasons.faster_grow").withStyle(ChatFormatting.LIGHT_PURPLE));
                    }

                    for (Season s : Season.values()) {
                        if(season == s) {
                            tooltip.add(Component.translatable("tooltip.seasons.season_speed",
                                    Component.translatable(s.getTranslationKey()).withStyle(s.getFormatting(), ChatFormatting.UNDERLINE),
                                    Component.translatable("tooltip.seasons.season_delimitator").withStyle(s.getFormatting()),
                                    Component.literal(String.format("%.1f", (CropConfigs.getSeasonCropMultiplier(cropIdentifier, s) * 100))).withStyle(ChatFormatting.WHITE)
                            ));
                        } else{
                            tooltip.add(Component.translatable("tooltip.seasons.season_speed",
                                    Component.translatable(s.getTranslationKey()).withStyle(s.getFormatting()),
                                    Component.translatable("tooltip.seasons.season_delimitator").withStyle(s.getFormatting()),
                                    Component.literal(String.format("%.1f", (CropConfigs.getSeasonCropMultiplier(cropIdentifier, s) * 100)))).withStyle(ChatFormatting.GRAY)
                            );
                        }
                    }
                } else {
                    if (multiplier != 0f && multiplier < 1.0f) {
                        tooltip.add(Component.translatable("tooltip.seasons.combined_grow",
                                Component.translatable("tooltip.seasons.slowed_grow"),
                                String.format("%.1f", (CropConfigs.getSeasonCropMultiplier(cropIdentifier, season) * 100))).withStyle(ChatFormatting.GOLD)
                        );
                    } else if (multiplier > 1.0f) {
                        tooltip.add(Component.translatable("tooltip.seasons.combined_grow",
                                Component.translatable("tooltip.seasons.faster_grow"),
                                String.format("%.1f", (CropConfigs.getSeasonCropMultiplier(cropIdentifier, season) * 100))).withStyle(ChatFormatting.LIGHT_PURPLE)
                        );
                    }
                    tooltip.add(Component.translatable("tooltip.seasons.show_more", sneakKey.getTranslatedKeyMessage().copy().withStyle(ChatFormatting.BLUE)).withStyle(ChatFormatting.GRAY));
                }
            }
        }
    }

}
