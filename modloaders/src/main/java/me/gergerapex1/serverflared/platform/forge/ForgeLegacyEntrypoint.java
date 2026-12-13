package me.gergerapex1.serverflared.platform.forge;

//? if forge && legacy_forge {
/*import me.gergerapex1.serverflared.ModPlatformInstance;
import net.minecraftforge.fml.common.Mod.EventHandler;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartedEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppingEvent;
import net.minecraftforge.fml.common.Mod;
import me.gergerapex1.serverflared.Constants;
import me.gergerapex1.serverflared.ServerFlared;
@Mod(modid = Constants.MOD_ID)
public class ForgeLegacyEntrypoint {
	private ForgeLegacyPlatform platform;
	@EventHandler
    public void init(FMLInitializationEvent event) {
		platform = new ForgeLegacyPlatform();
		ModPlatformInstance.setPlatform(platform);
		ModPlatformInstance.onInitialize();
	}
	@EventHandler
	public void onServerStarting(FMLServerStartingEvent event) {
		if (platform != null) {
			platform.setServer(event.getServer());
		}
		event.registerServerCommand(new ForgeLegacyCommand());
		ServerFlared.handleTunnel();
	}
	@EventHandler
	public void serverStopping(FMLServerStoppingEvent event) {
		ServerFlared.cleanup();
		if (platform != null) {
			platform.setServer(null);
		}
	}
	@EventHandler
	public void serverStarted(FMLServerStartedEvent event) {
		ServerFlared.startedServer();
	}
}
*///?}
