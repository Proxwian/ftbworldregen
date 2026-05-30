package com.proxwian.ftbworldregen;

import com.mojang.logging.LogUtils;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import org.slf4j.Logger;

@Mod(FtbWorldRegen.MOD_ID)
public class FtbWorldRegen {
    public static final String MOD_ID = "ftbworldregen";
    public static final Logger LOGGER = LogUtils.getLogger();

    private final VisitTracker visitTracker = new VisitTracker();
    private final ChunkRegenScanner chunkRegenScanner = new ChunkRegenScanner();

    public FtbWorldRegen() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, RegenConfig.SPEC);
        MinecraftForge.EVENT_BUS.register(visitTracker);
        MinecraftForge.EVENT_BUS.register(chunkRegenScanner);
        MinecraftForge.EVENT_BUS.register(new RegenCommands(chunkRegenScanner));
    }
}
