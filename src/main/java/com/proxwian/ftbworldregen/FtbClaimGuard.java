package com.proxwian.ftbworldregen;

import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

import java.util.List;
import java.util.OptionalInt;

public final class FtbClaimGuard {
    private FtbClaimGuard() {
    }

    public static boolean isProtectedByFtbChunks(ServerLevel level, ChunkPos pos) {
        try {
            FTBChunksAPI.API api = FTBChunksAPI.api();
            if (!api.isManagerLoaded()) {
                return true;
            }

            ChunkDimPos chunkDimPos = new ChunkDimPos(level.dimension(), pos.x, pos.z);
            if (api.getManager().getChunk(chunkDimPos) != null) {
                return true;
            }

            return RegenConfig.SKIP_FORCE_LOADED_CHUNKS.get() && api.isChunkForceLoaded(chunkDimPos);
        } catch (RuntimeException exception) {
            FtbWorldRegen.LOGGER.warn("Could not query FTB Chunks for {}; skipping it", pos, exception);
            return true;
        }
    }

    public static OptionalInt countClaimedChunks(List<? extends String> dimensionAllowlist) {
        try {
            FTBChunksAPI.API api = FTBChunksAPI.api();
            if (!api.isManagerLoaded()) {
                return OptionalInt.empty();
            }

            boolean allowAllDimensions = dimensionAllowlist.isEmpty();
            long claimedChunks = api.getManager().getAllClaimedChunks().stream()
                    .filter(chunk -> allowAllDimensions || dimensionAllowlist.contains(chunk.getPos().dimension().location().toString()))
                    .count();
            return OptionalInt.of(Math.toIntExact(claimedChunks));
        } catch (RuntimeException exception) {
            FtbWorldRegen.LOGGER.warn("Could not count FTB Chunks claims", exception);
            return OptionalInt.empty();
        }
    }
}
