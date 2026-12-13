package me.gergerapex1.serverflared.platform.velocity;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.velocitypowered.api.command.BrigadierCommand;
import com.velocitypowered.api.command.CommandManager;
import com.velocitypowered.api.command.CommandMeta;
import com.velocitypowered.api.command.CommandSource;
import com.velocitypowered.api.permission.Tristate;
import com.velocitypowered.api.proxy.ConsoleCommandSource;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import me.gergerapex1.serverflared.command.CommandSenderAdapter;
import me.gergerapex1.serverflared.command.PermissionHelper;
import me.gergerapex1.serverflared.command.ServerFlaredCommand;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

public class VelocityCommand {
	private VelocityCommand() {
	}

	public static void register(final VelocityEntrypoint plugin, final ProxyServer server) {
		if (server == null) {
			return;
		}
		CommandManager commandManager = server.getCommandManager();
		CommandMeta meta = commandManager.metaBuilder(ServerFlaredCommand.COMMAND_NAME)
				.aliases(ServerFlaredCommand.COMMAND_ALIAS)
				.plugin(plugin)
				.build();

		BrigadierCommand command = buildCommand();
		commandManager.register(meta, command);
	}


	private static BrigadierCommand buildCommand() {
		LiteralArgumentBuilder<CommandSource> root = BrigadierCommand.literalArgumentBuilder(
						ServerFlaredCommand.COMMAND_NAME)
				.requires(source -> ServerFlaredCommand.isAuthorized(wrapSource(source)))
				.executes(ctx -> {
					ServerFlaredCommand.execute(wrapSource(ctx.getSource()), new String[0]);
					return 1;
				});

		for (final String sub : ServerFlaredCommand.SUBCOMMANDS) {
			root.then(
					BrigadierCommand.literalArgumentBuilder(sub)
							.requires(source -> ServerFlaredCommand.isAuthorized(wrapSource(source)))
							.executes(ctx -> {
								ServerFlaredCommand.execute(wrapSource(ctx.getSource()), new String[]{sub});
								return 1;
							})
							.build()
			);
		}

		root.then(
				BrigadierCommand.requiredArgumentBuilder("args", StringArgumentType.greedyString())
						.requires(source -> ServerFlaredCommand.isAuthorized(wrapSource(source)))
						.suggests((CommandContext<CommandSource> ctx, SuggestionsBuilder builder) -> {
							String remaining = builder.getRemaining();
							String[] parts = remaining.isEmpty() ? new String[]{""} : remaining.split("\\s+", -1);
							for (String suggestion : ServerFlaredCommand.suggest(wrapSource(ctx.getSource()), parts)) {
								builder.suggest(suggestion);
							}
							return builder.buildFuture();
						})
						.executes(ctx -> {
							String raw = StringArgumentType.getString(ctx, "args");
							String[] args = raw.trim().isEmpty() ? new String[0] : raw.trim().split("\\s+");
							ServerFlaredCommand.execute(wrapSource(ctx.getSource()), args);
							return 1;
						})
		);

		return new BrigadierCommand(root.build());
	}

	public static CommandSenderAdapter wrapSource(final CommandSource source) {
		return new CommandSenderAdapter() {
			@Override
			public boolean isConsole() {
				return source instanceof ConsoleCommandSource;
			}

			@Override
			public boolean hasPermission(String node, int opLevel) {
				if (isConsole()) {
					return true;
				}
				Tristate permState = source.getPermissionValue(node);
				if (permState == Tristate.TRUE) {
					return true;
				}
				if (permState == Tristate.FALSE) {
					return false;
				}
				if (source instanceof Player player) {
					Boolean lpPerm = PermissionHelper.checkLuckPerms(player.getUniqueId(), node);
					return Boolean.TRUE.equals(lpPerm);
				}
				return false;
			}

			@Override
			public void sendMessage(String message) {
				sendComponent(source, createLiteralComponent(message));

			}

			@Override
			public void sendClickableUrl(String text, String url) {
				if (isConsole()) {
					sendMessage(text + " " + url);
					return;
				}
				sendClickableUrlComponent(source, text, url);
			}

			@Override
			public void sendCopyableText(String text, String copyValue) {
				if (isConsole()) {
					sendMessage(copyValue);
					return;
				}
				sendCopyableTextComponent(source, text, copyValue);
			}
		};
	}

	private static Component createLiteralComponent(String text) {
		if (text == null || text.isEmpty()) {
			return Component.empty();
		}
		return LegacyComponentSerializer.legacySection().deserialize(text);
	}

	private static void sendComponent(CommandSource source, Component component) {
		source.sendMessage(component);
	}

	private static void sendClickableUrlComponent(CommandSource source, String text, String url) {
		Component hoverText = createLiteralComponent("\u00A7eClick to open URL:\n\u00A7b" + url);
		Component comp = createLiteralComponent(text)
				.clickEvent(ClickEvent.openUrl(url))
				.hoverEvent(HoverEvent.showText(hoverText));
		sendComponent(source, comp);
	}

	private static void sendCopyableTextComponent(CommandSource source, String text, String copyValue) {
		Component hoverText = createLiteralComponent("\u00A7eClick to copy command to clipboard");
		Component comp = createLiteralComponent(text)
				.clickEvent(ClickEvent.copyToClipboard(copyValue))
				.hoverEvent(HoverEvent.showText(hoverText));
		sendComponent(source, comp);
	}
}
