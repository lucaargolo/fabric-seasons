package io.github.lucaargolo.seasons.commands;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import io.github.lucaargolo.seasons.FabricSeasons;
import io.github.lucaargolo.seasons.resources.CropConfigs;
import io.github.lucaargolo.seasons.utils.Season;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.locale.Language;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.arguments.blocks.BlockInput;
import net.minecraft.commands.arguments.blocks.BlockStateArgument;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

public class SeasonDebugCommand {

    @SuppressWarnings("deprecation")
    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher, CommandBuildContext commandRegistry)  {
        dispatcher.register(ClientCommands.literal("season_debug")
            .then(ClientCommands.literal("create_all_crops").executes(context -> {
                AtomicInteger index = new AtomicInteger();
                FabricSeasons.SEEDS_MAP.values().forEach(block -> {
                    Identifier cropId = BuiltInRegistries.BLOCK.getKey(block);
                    index.getAndIncrement();
                    createCrop(cropId);
                });
                context.getSource().sendFeedback(Component.literal("Successfully created "+index.get()+" crop entries."));
                return 1;
            }))
            .then(ClientCommands.literal("create_biome_translations").executes(context -> {
                AtomicInteger index = new AtomicInteger();
                LocalPlayer player = context.getSource().getPlayer();
                player.level().registryAccess().lookupOrThrow(Registries.BIOME).asHolderIdMap().forEach(biomeEntry -> {
                    biomeEntry.unwrapKey().ifPresent(biomeKey -> {
                        if(createTranslation(biomeKey.identifier())) {
                            index.getAndIncrement();
                        }
                    });
                });
                context.getSource().sendFeedback(Component.literal("Successfully created "+index.get()+" biome translations."));
                return 1;
            }))
            .then(ClientCommands.literal("create_block_variants")
                .then(ClientCommands.argument("block", BlockStateArgument.block()).executes(context -> {
                    BlockState state = context.getArgument("block", BlockInput.class).getState();
                    Optional<ResourceKey<Block>> optional = state.typeHolder().unwrapKey();
                    if(optional.isPresent()) {
                        Minecraft client = Minecraft.getInstance();
                        Identifier blockId = optional.get().identifier();
                        Optional<Resource> optional2 = client.getResourceManager().getResource(Identifier.fromNamespaceAndPath(blockId.getNamespace(), "blockstates/"+blockId.getPath()+".json"));
                        if(optional2.isPresent()) {
                            Resource blockState = optional2.get();
                            try {
                                HashSet<Identifier> models = collectModels(new HashSet<>(), JsonParser.parseReader(new InputStreamReader(blockState.open(), StandardCharsets.UTF_8)));
                                models.forEach((model) -> {
                                    Identifier modelId = Identifier.fromNamespaceAndPath(model.getNamespace(), "models/"+model.getPath()+".json");
                                    Optional<Resource> optional3 = client.getResourceManager().getResource(modelId);
                                    if(optional3.isPresent()) {
                                        Resource blockModel = optional3.get();
                                        try {
                                            HashMap<String, Identifier> textures = collectTextures(new HashMap<>(), client.getResourceManager(), JsonParser.parseReader(new InputStreamReader(blockModel.open(), StandardCharsets.UTF_8)));
                                            textures.forEach((name, id) -> {
                                                Optional<Resource> optional4 = client.getResourceManager().getResource(Identifier.fromNamespaceAndPath(id.getNamespace(), "textures/"+id.getPath()+".png"));
                                                if(optional4.isPresent()) {
                                                    Resource texture = optional4.get();
                                                    try {
                                                        copyTexture(id, texture.open());
                                                    } catch (Exception e) {
                                                        e.printStackTrace();
                                                    }
                                                }
                                            });
                                            createTextureIndex(modelId, textures);
                                        } catch (Exception e) {
                                            e.printStackTrace();
                                        }
                                    }
                                });
                            }catch (Exception e) {
                                e.printStackTrace();
                            }
                        }

                    }
                    return 1;
                })
            ))
            .then(ClientCommands.literal("create_item_variants")
                .then(ClientCommands.argument("item", ItemArgument.item()).executes(context -> {
                    Item item = ItemArgument.getItem(context, "item").item().value();
                    Optional<ResourceKey<Item>> optional = item.builtInRegistryHolder().unwrapKey();
                    if(optional.isPresent()) {
                        Minecraft client = Minecraft.getInstance();
                        Identifier itemId = optional.get().identifier();
                        Identifier modelId = Identifier.fromNamespaceAndPath(itemId.getNamespace(), "models/item/"+itemId.getPath()+".json");
                        Optional<Resource> optional2 = client.getResourceManager().getResource(modelId);
                        if(optional2.isPresent()) {
                            Resource itemModel = optional2.get();
                            try {
                                HashMap<String, Identifier> textures = collectTextures(new HashMap<>(), client.getResourceManager(), JsonParser.parseReader(new InputStreamReader(itemModel.open(), StandardCharsets.UTF_8)));
                                textures.forEach((name, id) -> {
                                    Optional<Resource> optional4 = client.getResourceManager().getResource(Identifier.fromNamespaceAndPath(id.getNamespace(), "textures/"+id.getPath()+".png"));
                                    if(optional4.isPresent()) {
                                        Resource texture = optional4.get();
                                        try {
                                            copyTexture(id, texture.open());
                                        } catch (Exception e) {
                                            e.printStackTrace();
                                        }
                                    }
                                });
                                createTextureIndex(modelId, textures);
                            } catch (Exception e) {
                                e.printStackTrace();
                            }
                        }
                    }
                    return 1;
                })
            ))
            .then(ClientCommands.literal("print_biomes").executes(context -> {
                LocalPlayer player = context.getSource().getPlayer();
                List<Holder<Biome>> entries = new ArrayList<>();
                player.level().registryAccess().lookupOrThrow(Registries.BIOME).asHolderIdMap().forEach(entries::add);
                entries.sort(Comparator.comparing(entry -> entry.unwrapKey().orElse(ResourceKey.create(Registries.BIOME, Identifier.parse("missingno"))).identifier().toString()));
                AtomicReference<String> str = new AtomicReference<>("\n");
                entries.forEach((entry) -> str.updateAndGet(s -> s + entry.unwrapKey().orElse(ResourceKey.create(Registries.BIOME, Identifier.parse("missingno"))).identifier().toString() + "\n"));
                System.out.println(str.get());
                return 1;
            }))
            .then(ClientCommands.literal("create_foliage_color")
                .then(ClientCommands.argument("color", IntegerArgumentType.integer()).executes(context -> {
                    int color = IntegerArgumentType.getInteger(context, "color");
                    LocalPlayer player = context.getSource().getPlayer();;
                    Season season = FabricSeasons.getCurrentSeason(player.level());
                    Holder<Biome> entry = player.level().getBiome(player.blockPosition());
                    Identifier id = entry.unwrapKey().orElseThrow().identifier();
                    context.getSource().sendFeedback(setBiomeColor(id, season, color, "foliage"));
                    return 1;
                }))
                .then(ClientCommands.argument("hex_color", StringArgumentType.string()).executes(context -> {
                    String hexColor = StringArgumentType.getString(context, "hex_color");
                    int color = Integer.parseInt(hexColor, 16);
                    LocalPlayer player = context.getSource().getPlayer();
                    Season season = FabricSeasons.getCurrentSeason(player.level());
                    Holder<Biome> entry = player.level().getBiome(player.blockPosition());
                    Identifier id = entry.unwrapKey().orElseThrow().identifier();
                    context.getSource().sendFeedback(setBiomeColor(id, season, color, "foliage"));
                    return 1;
                }))
                .executes(context -> {
                    LocalPlayer player = context.getSource().getPlayer();
                    Season season = FabricSeasons.getCurrentSeason(player.level());
                    Holder<Biome> entry = player.level().getBiome(player.blockPosition());
                    Identifier id = entry.unwrapKey().orElseThrow().identifier();
                    Biome biome = entry.value();
                    context.getSource().sendFeedback(setBiomeColor(id, season, biome.getFoliageColor(), "foliage"));
                    return 1;
                })
            )
            .then(ClientCommands.literal("create_grass_color")
                .then(ClientCommands.argument("color", IntegerArgumentType.integer()).executes(context -> {
                    int color = IntegerArgumentType.getInteger(context, "color");
                    LocalPlayer player = context.getSource().getPlayer();
                    Season season = FabricSeasons.getCurrentSeason(player.level());
                    Holder<Biome> entry = player.level().getBiome(player.blockPosition());
                    Identifier id = entry.unwrapKey().orElseThrow().identifier();
                    context.getSource().sendFeedback(setBiomeColor(id, season, color, "grass"));
                    return 1;
                }))
                .then(ClientCommands.argument("hex_color", StringArgumentType.string()).executes(context -> {
                    String hexColor = StringArgumentType.getString(context, "hex_color");
                    int color = Integer.parseInt(hexColor, 16);
                    LocalPlayer player = context.getSource().getPlayer();
                    Season season = FabricSeasons.getCurrentSeason(player.level());
                    Holder<Biome> entry = player.level().getBiome(player.blockPosition());
                    Identifier id = entry.unwrapKey().orElseThrow().identifier();
                    context.getSource().sendFeedback(setBiomeColor(id, season, color, "grass"));
                    return 1;
                }))
                .executes(context -> {
                    LocalPlayer player = context.getSource().getPlayer();
                    Season season = FabricSeasons.getCurrentSeason(player.level());
                    Holder<Biome> entry = player.level().getBiome(player.blockPosition());
                    Identifier id = entry.unwrapKey().orElseThrow().identifier();
                    Biome biome = entry.value();
                    context.getSource().sendFeedback(setBiomeColor(id, season, biome.getGrassColor(player.getX(), player.getZ()), "grass"));
                    return 1;
                })
            )
        );
    }

    private static HashMap<String, Identifier> collectTextures(HashMap<String, Identifier> map, ResourceManager manager, JsonElement element) throws IOException {
        JsonObject model = element.getAsJsonObject();
        
        if (model.has("parent")) {
            Identifier parent = Identifier.parse(model.get("parent").getAsString());
            Optional<Resource> optional = manager.getResource(Identifier.fromNamespaceAndPath(parent.getNamespace(), "models/" + parent.getPath() + ".json"));
            if (optional.isPresent()) {
                Resource parentModel = optional.get();
                collectTextures(map, manager, JsonParser.parseReader(new InputStreamReader(parentModel.open(), StandardCharsets.UTF_8)));
            }
        }
        
        if (model.has("textures")) {
            JsonObject textures = model.getAsJsonObject("textures");
            textures.entrySet().forEach((entry) -> {
                final Identifier identifier = Identifier.tryParse(entry.getValue().getAsString());
                if (identifier != null) {
                    map.put(entry.getKey(), identifier);
                }
            });
        }
        
        return map;
    }

    private static HashSet<Identifier> collectModels(HashSet<Identifier> set, JsonElement element) {
        if (element.isJsonObject()) {
            element.getAsJsonObject().entrySet().forEach((entry) -> {
                if (Objects.equals(entry.getKey(), "model") && entry.getValue().isJsonPrimitive() && entry.getValue().getAsJsonPrimitive().isString()) {
                    set.add(Identifier.parse(entry.getValue().getAsString()));
                } else {
                    collectModels(set, entry.getValue());
                }
            });
        } else if (element.isJsonArray()) {
            element.getAsJsonArray().forEach((innerElement) -> {
                collectModels(set, innerElement);
            });
        }
        return set;
    }

    @SuppressWarnings("ResultOfMethodCallIgnored")
    private static void createTextureIndex(Identifier id, HashMap<String, Identifier> textureMap)  {
        Path gamePath = FabricLoader.getInstance().getGameDir();
        String[] split = id.getPath().split("/");
        String last = split[split.length-1];
        split[split.length-1] = "";
        String join = String.join(File.separator, split);
        File resourcePath = new File(gamePath + File.separator + "resourcepacks" + File.separator + "seasons_debug" + File.separator + "assets" + File.separator + id.getNamespace() + File.separator + "seasons" + File.separator + join.substring(0, join.length()-1));
        resourcePath.mkdirs();
        File textureFile = new File(resourcePath.getPath() + File.separator + last);
        JsonObject textureJson = new JsonObject();
        try {
            textureFile.createNewFile();
            for(Season s : Season.values()) {
                if(s != Season.SPRING) {
                    JsonObject textureMapJson = new JsonObject();

                    textureMap.forEach((key, value) -> {
                        String[] innerSplit = value.getPath().split("/");
                        String innerLast = innerSplit[innerSplit.length-1];
                        innerSplit[innerSplit.length-1] = "";
                        String innerJoin = String.join("/", innerSplit);
                        textureMapJson.add(key, new JsonPrimitive(Identifier.fromNamespaceAndPath(value.getNamespace(),innerJoin + s.name().toLowerCase(Locale.ROOT) + "_" + innerLast).toString()));
                    });
                    textureJson.add(s.name().toLowerCase(Locale.ROOT), textureMapJson);
                }
            }
            JsonObject f = new JsonObject();
            f.add("textures", textureJson);
            String json = FabricSeasons.GSON.toJson(f);
            try (PrintWriter out = new PrintWriter(textureFile)) {
                out.println(json);
            }
        }catch (Exception exception) {
            throw new RuntimeException(exception);
        }
    }

    @SuppressWarnings("ResultOfMethodCallIgnored")
    private static void copyTexture(Identifier id, InputStream inputStream) {
        List<File> files = new ArrayList<>();
        for(Season s : Season.values()) {
            if(s != Season.SPRING) {
                Path gamePath = FabricLoader.getInstance().getGameDir();
                String[] split = id.getPath().split("/");
                String last = split[split.length-1];
                split[split.length-1] = "";
                String join = String.join(File.separator, split);
                File resourcePath = new File(gamePath + File.separator + "resourcepacks" + File.separator + "seasons_debug" + File.separator + "assets" + File.separator + id.getNamespace() + File.separator + "textures" + File.separator + join.substring(0, join.length()-1));
                resourcePath.mkdirs();
                File textureFile = new File(resourcePath.getPath() + File.separator + s.name().toLowerCase(Locale.ROOT) + "_" + last + ".png");
                files.add(textureFile);
            }
        }
        try {
            List<FileOutputStream> streams = new ArrayList<>();
            for(File f : files) {
                if(f.createNewFile()) {
                    streams.add(new FileOutputStream(f));
                }
            }
            int read;
            byte[] bytes = new byte[8192];
            while ((read = inputStream.read(bytes)) != -1) {
                for(FileOutputStream s : streams) {
                    s.write(bytes, 0, read);
                }
            }
            for(FileOutputStream s : streams) {
                s.close();
            }
        }catch (Exception exception) {
            throw new RuntimeException(exception);
        }
    }


    @SuppressWarnings("ResultOfMethodCallIgnored")
    private static Component setBiomeColor(Identifier id, Season season, int color, String type)  {
        Path gamePath = FabricLoader.getInstance().getGameDir();
        File resourcePath = new File(gamePath + File.separator + "resourcepacks" + File.separator + "seasons_debug" + File.separator + "assets" + File.separator + id.getNamespace() + File.separator + "seasons" + File.separator + type);
        resourcePath.mkdirs();
        File biomeFile = new File(resourcePath.getPath() + File.separator + id.getPath() + ".json");
        JsonObject biomeJson;
        try {
            if (biomeFile.createNewFile()) {
                biomeJson = new JsonObject();
                biomeJson.add(Season.SPRING.name().toLowerCase(Locale.ROOT), new JsonPrimitive(color));
                biomeJson.add(Season.SUMMER.name().toLowerCase(Locale.ROOT), new JsonPrimitive(color));
                biomeJson.add(Season.FALL.name().toLowerCase(Locale.ROOT), new JsonPrimitive(color));
                biomeJson.add(Season.WINTER.name().toLowerCase(Locale.ROOT), new JsonPrimitive(color));
            } else {
                biomeJson = JsonParser.parseString(new String(Files.readAllBytes(biomeFile.toPath()))).getAsJsonObject();
            }
            biomeJson.add(season.name().toLowerCase(Locale.ROOT), new JsonPrimitive(color));
            String json = FabricSeasons.GSON.toJson(biomeJson);
            try (PrintWriter out = new PrintWriter(biomeFile)) {
                out.println(json);
            }
        }catch (Exception exception) {
            throw new RuntimeException(exception);
        }
        return Component.literal("Successfully set "+id+" "+type+" color to "+color+" at "+biomeFile.getPath()).withStyle(style -> style.withColor(color).withClickEvent(new ClickEvent.CopyToClipboard(Integer.toHexString(color))));
    }

    private static void createCrop(Identifier id)  {
        Path gamePath = FabricLoader.getInstance().getGameDir();
        File dataPath = new File(gamePath + File.separator + "datapacks" + File.separator + "seasons_debug" + File.separator + "data" + File.separator + id.getNamespace() + File.separator + "seasons" + File.separator + "crop");
        dataPath.mkdirs();
        File cropFile = new File(dataPath.getPath() + File.separator + id.getPath() + ".json");
        JsonObject cropJson;
        try {
            if (cropFile.createNewFile()) {
                cropJson = new JsonObject();
                cropJson.add(Season.SPRING.name().toLowerCase(Locale.ROOT), new JsonPrimitive(CropConfigs.getSeasonCropMultiplier(id, Season.SPRING)));
                cropJson.add(Season.SUMMER.name().toLowerCase(Locale.ROOT), new JsonPrimitive(CropConfigs.getSeasonCropMultiplier(id, Season.SUMMER)));
                cropJson.add(Season.FALL.name().toLowerCase(Locale.ROOT), new JsonPrimitive(CropConfigs.getSeasonCropMultiplier(id, Season.FALL)));
                cropJson.add(Season.WINTER.name().toLowerCase(Locale.ROOT), new JsonPrimitive(CropConfigs.getSeasonCropMultiplier(id, Season.WINTER)));
            } else {
                cropJson = JsonParser.parseString(new String(Files.readAllBytes(cropFile.toPath()))).getAsJsonObject();
            }
            String json = FabricSeasons.GSON.toJson(cropJson);
            try (PrintWriter out = new PrintWriter(cropFile)) {
                out.println(json);
            }
        }catch (Exception exception) {
            throw new RuntimeException(exception);
        }
    }

    private static boolean createTranslation(Identifier id)  {
        Path gamePath = FabricLoader.getInstance().getGameDir();
        String translationKey = "biome."+id.getNamespace()+"."+id.getPath();
        String[] split = id.getPath().split("_");
        for(int i = 0; i < split.length; i++) {
            String s = split[i];
            String[] innerSplit = s.split("/");
            s = innerSplit[0];
            char c = s.charAt(0);
            s = s.replaceFirst(String.valueOf(c), String.valueOf(Character.toUpperCase(c)));
            split[i] = s;
        }
        String translation = String.join(" ", split);
        if(Language.getInstance().has(translationKey)) {
            return false;
        }
        File dataPath = new File(gamePath + File.separator + "resourcepacks" + File.separator + "seasons_debug" + File.separator + "assets" + File.separator + id.getNamespace());
        dataPath.mkdirs();
        File langFile = new File(dataPath.getPath() + File.separator + "en_us.json");
        JsonObject langJson;
        try {
            if (langFile.createNewFile()) {
                langJson = new JsonObject();
            } else {
                langJson = JsonParser.parseString(new String(Files.readAllBytes(langFile.toPath()))).getAsJsonObject();
            }
            if(!langJson.has(translationKey)) {
                langJson.add(translationKey, new JsonPrimitive(translation));
                String json = FabricSeasons.GSON.toJson(langJson);
                try (PrintWriter out = new PrintWriter(langFile)) {
                    out.println(json);
                }
            }
        }catch (Exception exception) {
            throw new RuntimeException(exception);
        }
        return true;
    }

}
