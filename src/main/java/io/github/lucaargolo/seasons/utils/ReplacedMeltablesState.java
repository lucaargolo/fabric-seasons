package io.github.lucaargolo.seasons.utils;

import io.github.lucaargolo.seasons.FabricSeasons;
import it.unimi.dsi.fastutil.longs.Long2ObjectArrayMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.Map;

import static io.github.lucaargolo.seasons.FabricSeasons.MOD_NAME;

public class ReplacedMeltablesState extends SavedData {

    Long2ObjectArrayMap<Long2ObjectArrayMap<BlockState>> chunkToReplaced = new Long2ObjectArrayMap<>();

    public BlockState getReplaced(BlockPos blockPos) {
        ChunkPos chunkPos = ChunkPos.containing(blockPos);
        Long2ObjectArrayMap<BlockState> posToReplaced = chunkToReplaced.get(chunkPos.pack());
        if(posToReplaced != null) {
            return posToReplaced.get(blockPos.asLong());
        }else{
            return null;
        }
    }

    public void setReplaced(BlockPos blockPos, BlockState replacedState) {
        ChunkPos chunkPos = ChunkPos.containing(blockPos);
        Long2ObjectArrayMap<BlockState> posToReplaced = chunkToReplaced.get(chunkPos.pack());
        if(posToReplaced != null) {
            if(replacedState != null) {
                posToReplaced.put(blockPos.asLong(), replacedState);
            }else{
                posToReplaced.remove(blockPos.asLong());
                if(posToReplaced.isEmpty()) {
                    chunkToReplaced.remove(chunkPos.pack());
                }
            }
        }else if(replacedState != null) {
            posToReplaced = new Long2ObjectArrayMap<>();
            posToReplaced.put(blockPos.asLong(), replacedState);
            chunkToReplaced.put(chunkPos.pack(), posToReplaced);
        }
        setDirty();
    }

    private static ReplacedMeltablesState fromMap(Map<String, Map<String, BlockState>> map) {
        ReplacedMeltablesState state = new ReplacedMeltablesState();
        map.forEach((key, inner) -> {
            try {
                Long2ObjectArrayMap<BlockState> posToReplaced = new Long2ObjectArrayMap<>();
                inner.forEach((innerKey, replacedState) -> posToReplaced.put(Long.parseLong(innerKey), replacedState));
                state.chunkToReplaced.put(Long.parseLong(key), posToReplaced);
            }catch (NumberFormatException exception) {
                FabricSeasons.LOGGER.error("["+MOD_NAME+"] Error reading replaced meltable blocks at "+key, exception);
            }
        });
        return state;
    }

    private Map<String, Map<String, BlockState>> toMap() {
        Map<String, Map<String, BlockState>> map = new HashMap<>();
        chunkToReplaced.long2ObjectEntrySet().fastForEach(entry -> {
            if(!entry.getValue().isEmpty()) {
                Map<String, BlockState> inner = new HashMap<>();
                entry.getValue().long2ObjectEntrySet().fastForEach(innerEntry -> inner.put(Long.toString(innerEntry.getLongKey()), innerEntry.getValue()));
                map.put(Long.toString(entry.getLongKey()), inner);
            }
        });
        return map;
    }

    // Same layout as the 1.21 NBT file: chunk key, then block position key, then the replaced block state.
    public static final Codec<ReplacedMeltablesState> CODEC = Codec.unboundedMap(Codec.STRING, Codec.unboundedMap(Codec.STRING, BlockState.CODEC)).xmap(ReplacedMeltablesState::fromMap, ReplacedMeltablesState::toMap);

    public static final SavedDataType<ReplacedMeltablesState> TYPE = new SavedDataType<>(FabricSeasons.identifier("replaced_meltables"), ReplacedMeltablesState::new, CODEC, null);
}
