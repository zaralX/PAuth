package ru.zaralx.pauth;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import org.slf4j.Logger;
import ru.zaralx.pauth.data.PlayerDatabase;

@Mod(Pauth.MODID)
public class Pauth {
    public static final String MODID = "pauth";
    public static final Logger LOGGER = LogUtils.getLogger();

    // NeoForge injects the mod event bus and container into the constructor.
    // No DisplayTest needed: this mod syncs no registry/network data, so vanilla and
    // modless clients can connect to a server running it.
    public Pauth(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        NeoForge.EVENT_BUS.addListener(this::onServerAboutToStart);
    }

    private void onServerAboutToStart(ServerAboutToStartEvent event) {
        PlayerDatabase.load();
    }
}
