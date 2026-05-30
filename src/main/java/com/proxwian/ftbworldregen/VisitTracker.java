package com.proxwian.ftbworldregen;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class VisitTracker {
    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }

        int interval = RegenConfig.VISIT_UPDATE_INTERVAL_TICKS.get();
        if (player.tickCount % interval != 0) {
            return;
        }

        VisitData data = VisitData.get(player.server);
        ChunkPos center = player.chunkPosition();
        int radius = RegenConfig.VISIT_RADIUS_CHUNKS.get();
        long now = System.currentTimeMillis();

        for (int x = center.x - radius; x <= center.x + radius; x++) {
            for (int z = center.z - radius; z <= center.z + radius; z++) {
                data.markVisited(player.level().dimension().location(), ChunkPos.asLong(x, z), now);
            }
        }
    }
}
