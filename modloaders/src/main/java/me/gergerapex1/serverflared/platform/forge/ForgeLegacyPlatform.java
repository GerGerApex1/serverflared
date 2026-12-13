package me.gergerapex1.serverflared.platform.forge;

//? forge && legacy_forge {
/*import me.gergerapex1.serverflared.platform.Platform;
import net.minecraftforge.fml.common.Loader;
import net.minecraft.server.MinecraftServer;
import java.nio.file.Path;
public class ForgeLegacyPlatform implements Platform {
	@Override
	public boolean isModLoaded(String modId) {
		return Loader.isModLoaded(modId);
	}

	private volatile MinecraftServer server;
    public void setServer(MinecraftServer server) {
        this.server = server;
    }

    @Override
    public boolean isDevelopmentEnvironment() {
        return false;
    }
	@Override
    public ModLoader getPlatformName() {
        return ModLoader.FORGE;
    }

    @Override
    public Path getGameDirectory() {
        return Loader.instance().getConfigDir().getParentFile().toPath();
    }

    @Override
    public Path getConfigDirectory() {
        return Loader.instance().getConfigDir().toPath();
    }

	@Override
	public int getServerPort() {
		MinecraftServer current = this.server;
		return current != null ? current.getServerPort() : 25565;
	}
	@Override
	public String getLocalAddress() {
		MinecraftServer current = this.server;
		return current != null ? current.getServerHostname() : "0.0.0.0";
	}
}
*///?}
