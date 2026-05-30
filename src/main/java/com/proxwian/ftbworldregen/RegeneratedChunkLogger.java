package com.proxwian.ftbworldregen;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.LevelResource;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;

public final class RegeneratedChunkLogger {
    private static final String LOG_FILE_NAME = "ftbworldregen-regenerated-chunks.log";

    private RegeneratedChunkLogger() {
    }

    public static void log(MinecraftServer server, ServerLevel level, ChunkPos pos) {
        Path logPath = server.getWorldPath(LevelResource.ROOT).resolve("logs").resolve(LOG_FILE_NAME);

        try {
            Files.createDirectories(logPath.getParent());
            try (BufferedWriter writer = Files.newBufferedWriter(
                    logPath,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
            )) {
                writer.write(Instant.now()
                        + " dimension=" + level.dimension().location()
                        + " chunkX=" + pos.x
                        + " chunkZ=" + pos.z
                        + " regionX=" + pos.getRegionX()
                        + " regionZ=" + pos.getRegionZ());
                writer.newLine();
            }
        } catch (IOException exception) {
            FtbWorldRegen.LOGGER.warn("Failed to write regenerated chunk log for chunk {} in {}", pos, level.dimension().location(), exception);
        }
    }
}
