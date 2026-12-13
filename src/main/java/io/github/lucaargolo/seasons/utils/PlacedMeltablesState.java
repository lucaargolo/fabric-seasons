package io.github.lucaargolo.seasons.utils;

import io.github.lucaargolo.seasons.FabricSeasons;
import it.unimi.dsi.fastutil.longs.Long2ObjectArrayMap;
import it.unimi.dsi.fastutil.longs.LongArraySet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.LongStream;

import static io.github.lucaargolo.seasons.FabricSeasons.MOD_NAME;

public class PlacedMeltablesState extends SavedData {

    Long2ObjectArrayMap<LongArraySet> chunkToPlaced = new Long2ObjectArrayMap<>();

    public boolean isManuallyPlaced(BlockPos blockPos) {
        ChunkPos chunkPos = ChunkPos.containing(blockPos);
        LongArraySet longArray = chunkToPlaced.get(chunkPos.pack());
        return longArray != null && longArray.contains(blockPos.asLong());
    }

    public void setManuallyPlaced(BlockPos blockPos, Boolean manuallyPlaced) {
        ChunkPos chunkPos = ChunkPos.containing(blockPos);
        LongArraySet longArray = chunkToPlaced.get(chunkPos.pack());
        if(longArray != null) {
            if(manuallyPlaced) {
                longArray.add(blockPos.asLong());
            }else{
                longArray.remove(blockPos.asLong());
                if(longArray.isEmpty()) {
                    chunkToPlaced.remove(chunkPos.pack());
                }
            }
        }else if(manuallyPlaced) {
            longArray = new LongArraySet();
            longArray.add(blockPos.asLong());
            chunkToPlaced.put(chunkPos.pack(), longArray);
        }
        setDirty();
    }

    private static PlacedMeltablesState fromMap(Map<String, LongStream> map) {
        PlacedMeltablesState state = new PlacedMeltablesState();
        map.forEach((key, positions) -> {
            try {
                state.chunkToPlaced.put(Long.parseLong(key), new LongArraySet(positions.toArray()));
            }catch (NumberFormatException exception) {
                FabricSeasons.LOGGER.error("["+MOD_NAME+"] Error reading manually placed meltable blocks at "+key, exception);
            }
        });
        return state;
    }

    private Map<String, LongStream> toMap() {
        Map<String, LongStream> map = new HashMap<>();
        chunkToPlaced.long2ObjectEntrySet().fastForEach(entry -> {
            if(!entry.getValue().isEmpty()) {
                map.put(Long.toString(entry.getLongKey()), LongStream.of(entry.getValue().toLongArray()));
            }
        });
        return map;
    }

    // Same layout as the 1.21 NBT file: one long array of block positions per chunk key.
    public static final Codec<PlacedMeltablesState> CODEC = Codec.unboundedMap(Codec.STRING, Codec.LONG_STREAM).xmap(PlacedMeltablesState::fromMap, PlacedMeltablesState::toMap);

    public static final SavedDataType<PlacedMeltablesState> TYPE = new SavedDataType<>(FabricSeasons.identifier("placed_meltables"), PlacedMeltablesState::new, CODEC, null);
}
