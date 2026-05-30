package com.proxwian.ftbworldregen;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class VisitData extends SavedData {
    private static final String DATA_NAME = FtbWorldRegen.MOD_ID + "_visits";

    private final Map<String, Map<Long, Long>> visitsByDimension = new HashMap<>();

    public static VisitData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(VisitData::load, VisitData::new, DATA_NAME);
    }

    public static VisitData load(CompoundTag tag) {
        VisitData data = new VisitData();
        CompoundTag dimensions = tag.getCompound("dimensions");

        for (String dimension : dimensions.getAllKeys()) {
            ListTag chunks = dimensions.getList(dimension, Tag.TAG_COMPOUND);
            Map<Long, Long> visits = data.visitsByDimension.computeIfAbsent(dimension, ignored -> new HashMap<>());
            for (Tag entryTag : chunks) {
                CompoundTag entry = (CompoundTag) entryTag;
                visits.put(entry.getLong("pos"), entry.getLong("lastVisit"));
            }
        }

        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        CompoundTag dimensions = new CompoundTag();

        visitsByDimension.forEach((dimension, visits) -> {
            ListTag chunks = new ListTag();
            visits.forEach((pos, lastVisit) -> {
                CompoundTag entry = new CompoundTag();
                entry.putLong("pos", pos);
                entry.putLong("lastVisit", lastVisit);
                chunks.add(entry);
            });
            dimensions.put(dimension, chunks);
        });

        tag.put("dimensions", dimensions);
        return tag;
    }

    public void markVisited(ResourceLocation dimension, long packedChunkPos, long timestamp) {
        visitsByDimension.computeIfAbsent(dimension.toString(), ignored -> new HashMap<>()).put(packedChunkPos, timestamp);
        setDirty();
    }

    public Long getLastVisit(ResourceLocation dimension, long packedChunkPos) {
        Map<Long, Long> visits = visitsByDimension.get(dimension.toString());
        return visits == null ? null : visits.get(packedChunkPos);
    }

    public int countTrackedChunks() {
        return visitsByDimension.values().stream().mapToInt(Map::size).sum();
    }

    public int countTrackedChunks(List<? extends String> dimensionAllowlist) {
        boolean allowAllDimensions = dimensionAllowlist.isEmpty();
        return visitsByDimension.entrySet().stream()
                .filter(entry -> allowAllDimensions || dimensionAllowlist.contains(entry.getKey()))
                .mapToInt(entry -> entry.getValue().size())
                .sum();
    }

    public int countStaleTrackedChunks(long cutoff, List<? extends String> dimensionAllowlist) {
        boolean allowAllDimensions = dimensionAllowlist.isEmpty();
        return visitsByDimension.entrySet().stream()
                .filter(entry -> allowAllDimensions || dimensionAllowlist.contains(entry.getKey()))
                .mapToInt(entry -> (int) entry.getValue().values().stream()
                        .filter(lastVisit -> lastVisit <= cutoff)
                        .count())
                .sum();
    }

    public int countTrackedChunksStaleBy(long cutoff, long timestamp, List<? extends String> dimensionAllowlist) {
        boolean allowAllDimensions = dimensionAllowlist.isEmpty();
        long maximumLastVisit = timestamp - (System.currentTimeMillis() - cutoff);
        return visitsByDimension.entrySet().stream()
                .filter(entry -> allowAllDimensions || dimensionAllowlist.contains(entry.getKey()))
                .mapToInt(entry -> (int) entry.getValue().values().stream()
                        .filter(lastVisit -> lastVisit <= maximumLastVisit)
                        .count())
                .sum();
    }

    public int clear() {
        int count = countTrackedChunks();
        visitsByDimension.clear();
        setDirty();
        return count;
    }
}
