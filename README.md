# FTB World Regen

Forge 1.20.1 server-side mod that regenerates chunks that have not been visited for a configurable number of days and are not claimed by FTB Chunks.

## Behavior

- Tracks player visits around each player every `visitUpdateIntervalTicks`.
- Scans world region files every `scanIntervalTicks`.
- Skips chunks claimed by FTB Chunks.
- Skips FTB force-loaded chunks when `skipForceLoadedChunks` is enabled.
- Skips currently loaded chunks when `skipLoadedChunks` is enabled.
- Scans a limited number of region files per pass to avoid long server-thread stalls.
- Deletes chunk, entity, and POI region records so Minecraft regenerates the chunk next time it loads.
- Existing chunks without visit data are ignored by default until a player visits them. Set `regenerateUnknownChunks=true` only if you intentionally want old untracked chunks to be eligible immediately.

## Commands

- `/ftbworldregen status`
- `/ftbworldregen scan now`
- `/ftbworldregen visits clear confirm`

`status` includes:

- `staleTracked`: tracked chunks that are older than `staleDays` in allowed dimensions.
- `staleSoon`: tracked chunks that are stale now or will become stale within 1, 3, and 7 days.
- `ftbClaimedProtected`: FTB Chunks claimed chunks in allowed dimensions. These chunks are protected and will not be regenerated.
- `lastSkipped`: why existing chunks from the previous scan were not regenerated: unknown visit data, recently visited, currently loaded, or protected by FTB Chunks.
- `maxRegenByDays`: the maximum chunks that can regenerate in 1-10 days with the current scan interval and per-scan chunk limit, assuming enough eligible chunks exist.
- `deleteForecastByDays`: a forecast capped by currently stale tracked chunks. The actual number can be lower because scans still skip claimed, force-loaded, loaded, missing, or otherwise protected chunks.

Regenerated chunks are also appended to `<world>/logs/ftbworldregen-regenerated-chunks.log`.

## Config

After first launch, edit the server config for this mod in the world's `serverconfig` folder.

Important options:

- `staleDays`: number of real-world days before an unvisited chunk can regenerate.
- `maxRegionFilesPerScan`: number of `.mca` region files to inspect each scan pass. Lower this first if TPS drops.
- `maxChunksPerScan`: cap per scan pass.
- `dimensionAllowlist`: empty scans all dimensions.
- `dryRun`: logs what would be regenerated without deleting anything.
- `regenerateUnknownChunks`: keep false for existing worlds unless you know what you are doing.

## Building

This project expects Gradle or a Gradle wrapper.

```powershell
gradle build
```

The mod uses the current CurseForge Maven coordinates for FTB Chunks Forge 1.20.1:

- `ftb-chunks-forge-2001.3.7.jar`
- `ftb-library-forge-2001.2.12.jar`
- `ftb-teams-forge-2001.3.1.jar`
