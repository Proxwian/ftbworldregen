package com.proxwian.ftbworldregen;

import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public class ChunkRegenScanner {
    private static final Pattern REGION_FILE_PATTERN = Pattern.compile("r\\.(-?\\d+)\\.(-?\\d+)\\.mca");

    private int tickCounter;
    private int lastScanDeleted;
    private int lastScanEligible;
    private int lastScanRegions;
    private int lastScanExistingChunks;
    private int lastScanUnknown;
    private int lastScanFresh;
    private int lastScanLoaded;
    private int lastScanProtected;
    private final Map<String, Integer> nextRegionIndexByDimension = new HashMap<>();

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !RegenConfig.ENABLED.get()) {
            return;
        }

        tickCounter++;
        if (tickCounter >= RegenConfig.SCAN_INTERVAL_TICKS.get()) {
            tickCounter = 0;
            scan(event.getServer());
        }
    }

    public int scan(MinecraftServer server) {
        lastScanDeleted = 0;
        lastScanEligible = 0;
        lastScanRegions = 0;
        lastScanExistingChunks = 0;
        lastScanUnknown = 0;
        lastScanFresh = 0;
        lastScanLoaded = 0;
        lastScanProtected = 0;

        VisitData visitData = VisitData.get(server);
        long cutoff = System.currentTimeMillis() - RegenConfig.STALE_DAYS.get() * 86_400_000L;
        int chunkLimit = RegenConfig.MAX_CHUNKS_PER_SCAN.get();
        int regionLimit = RegenConfig.MAX_REGION_FILES_PER_SCAN.get();

        for (ServerLevel level : server.getAllLevels()) {
            if (!isDimensionAllowed(level.dimension())) {
                continue;
            }

            Path regionDirectory = getDimensionDirectory(server, level).resolve("region");
            if (!Files.isDirectory(regionDirectory)) {
                continue;
            }

            List<Path> regionFiles = listRegionFiles(regionDirectory);
            if (regionFiles.isEmpty()) {
                continue;
            }

            String dimensionKey = level.dimension().location().toString();
            int nextRegionIndex = Math.floorMod(nextRegionIndexByDimension.getOrDefault(dimensionKey, 0), regionFiles.size());

            for (int scannedInDimension = 0; scannedInDimension < regionFiles.size(); scannedInDimension++) {
                if (lastScanEligible >= chunkLimit || lastScanRegions >= regionLimit) {
                    nextRegionIndexByDimension.put(dimensionKey, nextRegionIndex);
                    return lastScanDeleted;
                }

                Path regionFile = regionFiles.get(nextRegionIndex);
                nextRegionIndex = (nextRegionIndex + 1) % regionFiles.size();
                nextRegionIndexByDimension.put(dimensionKey, nextRegionIndex);

                lastScanRegions++;
                scanRegionFile(server, level, visitData, cutoff, chunkLimit, regionDirectory, regionFile);
            }
        }

        if (lastScanEligible > 0 || lastScanDeleted > 0 || lastScanRegions > 0) {
            FtbWorldRegen.LOGGER.info("World regen scan complete: {} region files, {} eligible, {} regenerated", lastScanRegions, lastScanEligible, lastScanDeleted);
        }
        return lastScanDeleted;
    }

    public int getLastScanDeleted() {
        return lastScanDeleted;
    }

    public int getLastScanEligible() {
        return lastScanEligible;
    }

    public int getLastScanRegions() {
        return lastScanRegions;
    }

    private void scanRegionFile(MinecraftServer server, ServerLevel level, VisitData visitData, long cutoff, int limit, Path regionDirectory, Path regionFilePath) {
        Optional<RegionCoordinates> coordinates = parseRegionCoordinates(regionFilePath.getFileName().toString());
        if (coordinates.isEmpty()) {
            return;
        }

        try (RegionFile regionFile = new RegionFile(regionFilePath, regionDirectory, true)) {
            RegionCoordinates region = coordinates.get();
            for (int localX = 0; localX < 32; localX++) {
                for (int localZ = 0; localZ < 32; localZ++) {
                    if (lastScanEligible >= limit) {
                        return;
                    }

                    ChunkPos pos = new ChunkPos(region.x * 32 + localX, region.z * 32 + localZ);
                    if (!regionFile.hasChunk(pos)) {
                        continue;
                    }

                    lastScanExistingChunks++;
                    Eligibility eligibility = getEligibility(level, visitData, cutoff, pos);
                    recordEligibility(eligibility);
                    if (eligibility != Eligibility.ELIGIBLE) {
                        continue;
                    }

                    lastScanEligible++;
                    regenerateChunk(server, level, regionDirectory, regionFile, pos);
                }
            }
        } catch (IOException exception) {
            FtbWorldRegen.LOGGER.warn("Failed to scan region file {}", regionFilePath, exception);
        }
    }

    private Eligibility getEligibility(ServerLevel level, VisitData visitData, long cutoff, ChunkPos pos) {
        Long lastVisit = visitData.getLastVisit(level.dimension().location(), pos.toLong());
        if (lastVisit == null) {
            return RegenConfig.REGENERATE_UNKNOWN_CHUNKS.get() ? Eligibility.ELIGIBLE : Eligibility.UNKNOWN;
        }

        if (lastVisit > cutoff) {
            return Eligibility.FRESH;
        }

        if (RegenConfig.SKIP_LOADED_CHUNKS.get() && level.hasChunk(pos.x, pos.z)) {
            return Eligibility.LOADED;
        }

        return FtbClaimGuard.isProtectedByFtbChunks(level, pos) ? Eligibility.PROTECTED : Eligibility.ELIGIBLE;
    }

    private void recordEligibility(Eligibility eligibility) {
        switch (eligibility) {
            case ELIGIBLE -> {
            }
            case UNKNOWN -> lastScanUnknown++;
            case FRESH -> lastScanFresh++;
            case LOADED -> lastScanLoaded++;
            case PROTECTED -> lastScanProtected++;
        }
    }

    private void regenerateChunk(MinecraftServer server, ServerLevel level, Path regionDirectory, RegionFile chunkRegionFile, ChunkPos pos) throws IOException {
        if (RegenConfig.DRY_RUN.get()) {
            FtbWorldRegen.LOGGER.info("Dry run: chunk {} in {} is eligible for regeneration", pos, level.dimension().location());
            return;
        }

        chunkRegionFile.clear(pos);
        clearAuxiliaryRegion(level, regionDirectory, "entities", pos);
        clearAuxiliaryRegion(level, regionDirectory, "poi", pos);
        lastScanDeleted++;
        RegeneratedChunkLogger.log(server, level, pos);
        FtbWorldRegen.LOGGER.info("Regenerated stale unclaimed chunk {} in {}", pos, level.dimension().location());
    }

    private void clearAuxiliaryRegion(ServerLevel level, Path chunkRegionDirectory, String siblingName, ChunkPos pos) {
        Path dimensionDirectory = chunkRegionDirectory.getParent();
        if (dimensionDirectory == null) {
            return;
        }

        Path auxiliaryDirectory = dimensionDirectory.resolve(siblingName);
        Path auxiliaryFile = auxiliaryDirectory.resolve("r." + pos.getRegionX() + "." + pos.getRegionZ() + ".mca");
        if (!Files.exists(auxiliaryFile)) {
            return;
        }

        try (RegionFile auxiliaryRegionFile = new RegionFile(auxiliaryFile, auxiliaryDirectory, true)) {
            if (auxiliaryRegionFile.hasChunk(pos)) {
                auxiliaryRegionFile.clear(pos);
            }
        } catch (IOException exception) {
            FtbWorldRegen.LOGGER.warn("Failed to clear {} data for chunk {} in {}", siblingName, pos, level.dimension().location(), exception);
        }
    }

    private boolean isDimensionAllowed(ResourceKey<Level> dimension) {
        List<? extends String> allowlist = RegenConfig.DIMENSION_ALLOWLIST.get();
        return allowlist.isEmpty() || allowlist.contains(dimension.location().toString());
    }

    private static Path getDimensionDirectory(MinecraftServer server, ServerLevel level) {
        if (level.dimension() == Level.OVERWORLD) {
            return server.getWorldPath(LevelResource.ROOT);
        }
        ResourceLocation location = level.dimension().location();
        return server.getWorldPath(LevelResource.ROOT).resolve("dimensions").resolve(location.getNamespace()).resolve(location.getPath());
    }

    private static List<Path> listRegionFiles(Path regionDirectory) {
        try (Stream<Path> paths = Files.list(regionDirectory)) {
            return paths
                    .filter(path -> REGION_FILE_PATTERN.matcher(path.getFileName().toString()).matches())
                    .sorted(Comparator.comparing(path -> path.getFileName().toString()))
                    .toList();
        } catch (IOException exception) {
            FtbWorldRegen.LOGGER.warn("Failed to list region directory {}", regionDirectory, exception);
            return List.of();
        }
    }

    private static Optional<RegionCoordinates> parseRegionCoordinates(String fileName) {
        Matcher matcher = REGION_FILE_PATTERN.matcher(fileName);
        if (!matcher.matches()) {
            return Optional.empty();
        }
        return Optional.of(new RegionCoordinates(Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2))));
    }

    private record RegionCoordinates(int x, int z) {
    }

    public int getLastScanExistingChunks() {
        return lastScanExistingChunks;
    }

    public int getLastScanUnknown() {
        return lastScanUnknown;
    }

    public int getLastScanFresh() {
        return lastScanFresh;
    }

    public int getLastScanLoaded() {
        return lastScanLoaded;
    }

    public int getLastScanProtected() {
        return lastScanProtected;
    }

    private enum Eligibility {
        ELIGIBLE,
        UNKNOWN,
        FRESH,
        LOADED,
        PROTECTED
    }
}
