package me.gergerapex1.serverflared.platform.velocity;

import com.google.inject.Inject;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.proxy.ListenerBoundEvent;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.event.proxy.ProxyShutdownEvent;
import com.velocitypowered.api.network.ListenerType;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.ProxyServer;
import java.nio.file.Path;
import me.gergerapex1.serverflared.Constants;
import me.gergerapex1.serverflared.ModPlatformInstance;
import me.gergerapex1.serverflared.ServerFlared;

@Plugin(id = Constants.MOD_ID, name = Constants.MOD_FRIENDLY_NAME, version = Constants.MOD_VERSION, url = Constants.MOD_URL, authors = {Constants.MOD_AUTHOR})
public class VelocityEntrypoint {
	private final ProxyServer server;
	private final Path dataDirectory;
	@Inject
	public VelocityEntrypoint(ProxyServer server, @DataDirectory final Path dataDirectory) {
		this.server = server;
		this.dataDirectory = dataDirectory;
	}
	@Subscribe
	public void onProxyInitialization(ProxyInitializeEvent event) {
		ModPlatformInstance.setPlatform(new VelocityPlatform(server, dataDirectory));
		ModPlatformInstance.onInitialize();
		VelocityCommand.register(this, server);
		ServerFlared.handleTunnel();
	}
	@Subscribe
	public void onListenerBound(ListenerBoundEvent event) {
		if (event.getListenerType() == ListenerType.MINECRAFT) {
			ServerFlared.startedServer();
		}
	}
	@Subscribe
	public void onProxyShutdown(ProxyShutdownEvent event) {
		ServerFlared.cleanup();
	}
}
