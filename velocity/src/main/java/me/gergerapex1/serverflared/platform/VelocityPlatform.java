package me.gergerapex1.serverflared.platform;

import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.ProxyServer;
import java.nio.file.Path;
import me.gergerapex1.serverflared.platform.Platform.ModLoader;

public class VelocityPlatform implements Platform{
	private final ProxyServer server;
	private final Path dataDirectory;
	public VelocityPlatform(ProxyServer server, Path dataDirectory) {
		this.server = server;
		this.dataDirectory = dataDirectory;
	}

	@Override
	public boolean isModLoaded(String pluginId) {
		return server.getPluginManager().isLoaded(pluginId);
	}

	@Override
	public boolean isDevelopmentEnvironment() {
		return false;
	}

	@Override
	public Path getGameDirectory() {
		return dataDirectory.getParent().getParent();
	}

	@Override
	public Path getConfigDirectory() {
		return dataDirectory;
	}

	@Override
	public int getServerPort() {
		return server.getBoundAddress().getPort();
	}

	@Override
	public String getLocalAddress() {
		return server.getBoundAddress().getAddress().getHostAddress();
	}

	@Override
	public ModLoader getPlatformName() {
		return ModLoader.VELOCITY;
	}
}
