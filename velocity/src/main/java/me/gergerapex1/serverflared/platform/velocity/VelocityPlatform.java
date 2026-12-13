package me.gergerapex1.serverflared.platform.velocity;

import com.velocitypowered.api.proxy.ProxyServer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import me.gergerapex1.serverflared.platform.Platform;

public class VelocityPlatform implements Platform {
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
		Path normalized = dataDirectory.toAbsolutePath().normalize();
		Path pluginsDir = normalized.getParent();
		Path rootDir = (pluginsDir != null) ? pluginsDir.getParent() : null;
		if (rootDir != null) {
			return rootDir;
		}
		return (pluginsDir != null) ? pluginsDir : normalized;
	}

	@Override
	public Path getConfigDirectory() {
		return dataDirectory.toAbsolutePath().normalize();
	}

	@Override
	public int getServerPort() {
		InetSocketAddress bound = server.getBoundAddress();
		return bound != null ? bound.getPort() : 25565;
	}

	@Override
	public String getLocalAddress() {
		InetSocketAddress bound = server.getBoundAddress();
		if (bound == null) {
			return "localhost";
		}
		InetAddress addr = bound.getAddress();
		return addr != null ? addr.getHostAddress() : bound.getHostString();
	}

	@Override
	public ModLoader getPlatformName() {
		return ModLoader.VELOCITY;
	}
}
