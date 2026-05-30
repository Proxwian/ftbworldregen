package com.proxwian.ftbworldregen;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.List;

public class RegenCommands {
    private final ChunkRegenScanner scanner;

    public RegenCommands(ChunkRegenScanner scanner) {
        this.scanner = scanner;
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("ftbworldregen")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("status").executes(context -> {
                    MinecraftServer server = context.getSource().getServer();
                    VisitData visitData = VisitData.get(server);
                    List<? extends String> dimensionAllowlist = RegenConfig.DIMENSION_ALLOWLIST.get();
                    long staleCutoff = getStaleCutoff();
                    int tracked = visitData.countTrackedChunks();
                    int trackedAllowed = visitData.countTrackedChunks(dimensionAllowlist);
                    int staleTracked = visitData.countStaleTrackedChunks(staleCutoff, dimensionAllowlist);
                    context.getSource().sendSuccess(() -> Component.literal(
                            "FTB World Regen: tracked=" + tracked
                                    + ", trackedAllowed=" + trackedAllowed
                                    + ", staleTracked=" + staleTracked
                                    + ", staleSoon=" + formatStaleSoon(staleCutoff, visitData, dimensionAllowlist)
                                    + ", ftbClaimedProtected=" + formatFtbClaimedProtected(dimensionAllowlist)
                                    + ", enabled=" + RegenConfig.ENABLED.get()
                                    + ", staleDays=" + RegenConfig.STALE_DAYS.get()
                                    + ", scanIntervalTicks=" + RegenConfig.SCAN_INTERVAL_TICKS.get()
                                    + ", maxRegionFilesPerScan=" + RegenConfig.MAX_REGION_FILES_PER_SCAN.get()
                                    + ", maxChunksPerScan=" + RegenConfig.MAX_CHUNKS_PER_SCAN.get()
                                    + ", lastRegions=" + scanner.getLastScanRegions()
                                    + ", lastExistingChunks=" + scanner.getLastScanExistingChunks()
                                    + ", lastEligible=" + scanner.getLastScanEligible()
                                    + ", lastRegenerated=" + scanner.getLastScanDeleted()
                                    + ", lastSkipped={unknown=" + scanner.getLastScanUnknown()
                                    + ", fresh=" + scanner.getLastScanFresh()
                                    + ", loaded=" + scanner.getLastScanLoaded()
                                    + ", protected=" + scanner.getLastScanProtected()
                                    + "}"
                                    + ", maxRegenByDays=" + formatMaxRegenByDays()
                                    + ", deleteForecastByDays=" + formatDeleteForecastByDays(staleTracked)
                                    + ", dryRun=" + RegenConfig.DRY_RUN.get()
                                    + ", regenerateUnknownChunks=" + RegenConfig.REGENERATE_UNKNOWN_CHUNKS.get()
                    ), false);
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("visits")
                        .then(Commands.literal("clear")
                                .then(Commands.literal("confirm").executes(context -> {
                                    int cleared = VisitData.get(context.getSource().getServer()).clear();
                                    context.getSource().sendSuccess(() -> Component.literal("FTB World Regen cleared " + cleared + " tracked chunk visits."), true);
                                    return cleared;
                                }))))
                .then(Commands.literal("scan")
                        .then(Commands.literal("now").executes(context -> {
                            int regenerated = scanner.scan(context.getSource().getServer());
                            context.getSource().sendSuccess(() -> Component.literal("FTB World Regen scan complete. Regenerated " + regenerated + " chunks."), true);
                            return regenerated;
                        })));

        event.getDispatcher().register(root);
    }

    private static long getStaleCutoff() {
        return System.currentTimeMillis() - RegenConfig.STALE_DAYS.get() * 86_400_000L;
    }

    private static String formatMaxRegenByDays() {
        return formatRegenByDays(Long.MAX_VALUE);
    }

    private static String formatDeleteForecastByDays(long pendingChunks) {
        return formatRegenByDays(pendingChunks);
    }

    private static String formatStaleSoon(long staleCutoff, VisitData visitData, List<? extends String> dimensionAllowlist) {
        long now = System.currentTimeMillis();
        return "now=" + visitData.countTrackedChunksStaleBy(staleCutoff, now, dimensionAllowlist)
                + ", 1d=" + visitData.countTrackedChunksStaleBy(staleCutoff, now + 86_400_000L, dimensionAllowlist)
                + ", 3d=" + visitData.countTrackedChunksStaleBy(staleCutoff, now + 3L * 86_400_000L, dimensionAllowlist)
                + ", 7d=" + visitData.countTrackedChunksStaleBy(staleCutoff, now + 7L * 86_400_000L, dimensionAllowlist);
    }

    private static String formatFtbClaimedProtected(List<? extends String> dimensionAllowlist) {
        return FtbClaimGuard.countClaimedChunks(dimensionAllowlist)
                .stream()
                .mapToObj(String::valueOf)
                .findFirst()
                .orElse("unavailable");
    }

    private static String formatRegenByDays(long pendingChunks) {
        long ticksPerDay = 1_728_000L;
        long scanIntervalTicks = RegenConfig.SCAN_INTERVAL_TICKS.get();
        long maxChunksPerScan = RegenConfig.MAX_CHUNKS_PER_SCAN.get();
        StringBuilder builder = new StringBuilder();

        for (int days = 1; days <= 10; days++) {
            if (days > 1) {
                builder.append(", ");
            }
            long scans = days * ticksPerDay / scanIntervalTicks;
            long maxRegenerated = scans * maxChunksPerScan;
            builder.append(days).append("d=").append(Math.min(pendingChunks, maxRegenerated));
        }

        return builder.toString();
    }
}
