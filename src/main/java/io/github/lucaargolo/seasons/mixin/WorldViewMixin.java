package io.github.lucaargolo.seasons.mixin;

import io.github.lucaargolo.seasons.FabricSeasons;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(LevelReader.class)
public interface WorldViewMixin {

    @Shadow @Nullable ChunkAccess getChunk(int chunkX, int chunkZ, ChunkStatus targetStatus, boolean loadOrGenerate);

    @Shadow Holder<Biome> getUncachedBiome(int x, int y, int z);

    /**
     * @author D4rkness_King
     * @reason I need to change how all the biomes are perceived by Minecraft,
     *   without actually changing the original values so that i dont screw up
     *   world generation. Upon extensive testing, i found out that this works.
     *   Since 26.1 every biome lookup by position goes through this method.
     */
    @Overwrite
    default Holder<Biome> getBiome(int x, int y, int z) {
        ChunkAccess chunk = this.getChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z), ChunkStatus.BIOMES, false);
        Holder<Biome> biomeEntry = chunk != null ? chunk.getBiome(x, y, z) : this.getUncachedBiome(x, y, z);
        if (this instanceof Level level) {
            FabricSeasons.injectBiomeTemperature(biomeEntry, level);
        }
        return biomeEntry;
    }

}
