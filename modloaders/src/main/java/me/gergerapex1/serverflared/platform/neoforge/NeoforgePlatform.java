package me.gergerapex1.serverflared.platform.neoforge;

//? neoforge {
/*import me.gergerapex1.serverflared.platform.Platform;
import java.nio.file.Path;
import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

public class NeoforgePlatform implements Platform {
	@Override
	public boolean isModLoaded(String modId) {
		return ModList.get().isLoaded(modId);
	}
    @Override
    public ModLoader getPlatformName() {
        return ModLoader.NEOFORGE;
    }


    @Override
    public boolean isDevelopmentEnvironment() {
		//? if >= 26 {
		/^return !FMLLoader.getCurrent().isProduction();
		^///? } else {
		return !FMLLoader.isProduction();
		//?}
    }

    @Override
    public Path getGameDirectory() {
        return FMLPaths.GAMEDIR.get();
    }

    @Override
    public Path getConfigDirectory() {
        return FMLPaths.CONFIGDIR.get();
    }

	@Override
	public int getServerPort() {
		MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
		return server != null ? server.getPort() : 25565;
	}
	@Override
	public String getLocalAddress() {
		MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
		return server != null ? server.getLocalIp() : "0.0.0.0";
	}
}
*///?}
