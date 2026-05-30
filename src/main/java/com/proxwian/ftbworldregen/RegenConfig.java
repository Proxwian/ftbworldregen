package com.proxwian.ftbworldregen;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

public final class RegenConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.BooleanValue ENABLED;
    public static final ForgeConfigSpec.IntValue STALE_DAYS;
    public static final ForgeConfigSpec.IntValue VISIT_RADIUS_CHUNKS;
    public static final ForgeConfigSpec.IntValue VISIT_UPDATE_INTERVAL_TICKS;
    public static final ForgeConfigSpec.IntValue SCAN_INTERVAL_TICKS;
    public static final ForgeConfigSpec.IntValue MAX_REGION_FILES_PER_SCAN;
    public static final ForgeConfigSpec.IntValue MAX_CHUNKS_PER_SCAN;
    public static final ForgeConfigSpec.BooleanValue REGENERATE_UNKNOWN_CHUNKS;
    public static final ForgeConfigSpec.BooleanValue SKIP_LOADED_CHUNKS;
    public static final ForgeConfigSpec.BooleanValue SKIP_FORCE_LOADED_CHUNKS;
    public static final ForgeConfigSpec.BooleanValue DRY_RUN;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> DIMENSION_ALLOWLIST;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("regeneration");

        ENABLED = builder.comment("Master switch for automatic chunk regeneration.")
                .define("enabled", true);
        STALE_DAYS = builder.comment("Chunks are eligible after this many real-world days without a player visit.")
                .defineInRange("staleDays", 14, 1, 3650);
        VISIT_RADIUS_CHUNKS = builder.comment("Marks chunks around each player as visited. 0 means only the chunk the player is standing in.")
                .defineInRange("visitRadiusChunks", 8, 0, 64);
        VISIT_UPDATE_INTERVAL_TICKS = builder.comment("How often each player refreshes nearby chunk visit timestamps.")
                .defineInRange("visitUpdateIntervalTicks", 200, 20, 72000);
        SCAN_INTERVAL_TICKS = builder.comment("How often the server scans region files for stale chunks.")
                .defineInRange("scanIntervalTicks", 12000, 200, 1728000);
        MAX_REGION_FILES_PER_SCAN = builder.comment("Maximum .mca region files to inspect per scan pass. Lower this if scans cause TPS drops.")
                .defineInRange("maxRegionFilesPerScan", 4, 1, 1024);
        MAX_CHUNKS_PER_SCAN = builder.comment("Maximum chunks to regenerate per scan pass.")
                .defineInRange("maxChunksPerScan", 32, 1, 4096);
        REGENERATE_UNKNOWN_CHUNKS = builder.comment("If false, chunks with no stored visit timestamp are ignored until a player visits them. Keep false when installing on an existing world.")
                .define("regenerateUnknownChunks", false);
        SKIP_LOADED_CHUNKS = builder.comment("Skip chunks currently loaded by the server.")
                .define("skipLoadedChunks", true);
        SKIP_FORCE_LOADED_CHUNKS = builder.comment("Skip chunks force-loaded by FTB Chunks, even if they are unclaimed for some reason.")
                .define("skipForceLoadedChunks", true);
        DRY_RUN = builder.comment("Log eligible chunks but do not delete chunk data.")
                .define("dryRun", false);
        DIMENSION_ALLOWLIST = builder.comment("Dimensions to scan. Empty means all server dimensions. Example: [\"minecraft:overworld\", \"minecraft:the_nether\"]")
                .defineListAllowEmpty("dimensionAllowlist", List.of(), value -> value instanceof String);

        builder.pop();
        SPEC = builder.build();
    }

    private RegenConfig() {
    }
}
