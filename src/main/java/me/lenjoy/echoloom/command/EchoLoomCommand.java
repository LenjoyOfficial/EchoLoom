package me.lenjoy.echoloom.command;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.google.common.collect.Lists;
import me.lenjoy.echoloom.EchoLoomPlugin;
import me.lenjoy.echoloom.model.Anchor;
import me.lenjoy.echoloom.model.PulseRecord;
import me.lenjoy.echoloom.network.ResonanceNetwork;
import me.lenjoy.echoloom.simulation.PulseScheduler;
import me.lenjoy.echoloom.storage.EchoLoomConfig;
import me.lenjoy.echoloom.structure.BlockKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class EchoLoomCommand implements CommandExecutor, TabCompleter {
	@Override
	public boolean onCommand(@NotNull final CommandSender sender, @NotNull final Command command, @NotNull final String label, final @NotNull String @NotNull [] args) {
		if (!(sender instanceof final Player player))
			return false;

		switch (args[0].toLowerCase(Locale.ROOT)) {
			case "give":
				handleGive(player, args);
				break;
			case "inspect":
				handleInspect(player, args);
				break;
			case "clusters":
				handleClusters(player, args);
				break;
		}

		return true;
	}

	private void handleGive(final Player player, final String[] args) {
		final EchoLoomPlugin plugin = EchoLoomPlugin.getInstance();
		Player recipient = player;

		if (args.length == 2) {
			recipient = Bukkit.getPlayer(args[1]);

			if (recipient == null) {
				player.sendMessage(Component.text("Player '" + args[1] + "' is not online!", NamedTextColor.RED));
				return;
			}
		}

		recipient.give(plugin.createTuningForkItem());
	}

	private void handleInspect(final Player player, final String[] args) {
		final RayTraceResult result = player.rayTraceBlocks(7);
		if (result == null || result.getHitBlock() == null)
			return;

		final ResonanceNetwork network = EchoLoomPlugin.getResonanceNetwork();
		final Anchor anchor = network.getAnchorAt(new BlockKey(result.getHitBlock().getLocation()));
		if (anchor == null)
			return;

		final List<Component> lines = Lists.newArrayList(
				Component.text("Inspecting Anchor ", NamedTextColor.AQUA)
						.append(Component.text("#" + anchor.getId(), NamedTextColor.YELLOW))
						.append(Component.text(":", NamedTextColor.AQUA)),
				Component.text("- Role: ", NamedTextColor.GRAY).append(Component.text(anchor.getRole().name(), NamedTextColor.YELLOW)),
				Component.text("- Cluster ID: ", NamedTextColor.GRAY).append(Component.text(network.getClusterId(anchor), NamedTextColor.YELLOW)),
				Component.text("- Links: ", NamedTextColor.GRAY)
		);
		final List<Anchor> linked = network.getLinkedAnchors(anchor);
		for (final Anchor other : linked) {
			lines.add(Component.text("  > Anchor ", TextColor.color(0xE29EF5)).append(Component.text("#" + other.getId(), NamedTextColor.YELLOW)));
			lines.add(Component.text("    Weight: ", NamedTextColor.GRAY).append(Component.text(network.getLink(anchor, other).weight(), NamedTextColor.GREEN)));
		}
		lines.add(Component.text("- Pulse history: ", NamedTextColor.GRAY).append(Component.text(anchor.getRole().name(), NamedTextColor.YELLOW)));
		for (int i = anchor.getPulseHistory().size() - 1; i >= 0; i--) {
			final PulseRecord pulse = anchor.getPulseHistory().get(i);
			final long diff = PulseScheduler.getInstance().getCurrentTick() - pulse.getArrivalTick();
			lines.add(Component.text("  > ", NamedTextColor.GRAY)
					.append(Component.text(diff + " ticks ago: ", NamedTextColor.YELLOW))
					.append(Component.text("Amplitude ", NamedTextColor.GRAY))
					.append(Component.text(pulse.getAmplitude(), NamedTextColor.AQUA))
					.append(Component.text(", frequency ", NamedTextColor.GRAY))
					.append(Component.text(pulse.getFrequency(), NamedTextColor.AQUA))
					.append(Component.text(", overdrive: ", NamedTextColor.GRAY))
					.append(Component.text(pulse.isOverdrive(), NamedTextColor.RED))
			);
		}

		lines.forEach(player::sendMessage);
	}

	private void handleClusters(final Player player, final String[] args) {
		final ResonanceNetwork network = EchoLoomPlugin.getResonanceNetwork();
		final Map<Integer, List<Anchor>> clusters = new HashMap<>();

		for (final Anchor anchor : network.getAllAnchors()) {
			clusters.computeIfAbsent(network.getClusterId(anchor), id -> new ArrayList<>()).add(anchor);
		}

		final EchoLoomConfig config = EchoLoomPlugin.getConfiguration();
		final PulseScheduler pulseScheduler = PulseScheduler.getInstance();
		final List<Component> lines = new ArrayList<>();

		for (final Map.Entry<Integer, List<Anchor>> entry : clusters.entrySet()) {
			int edgeCount = 0;
			for (int i = 0; i < entry.getValue().size(); i++) {
				for (int j = i + 1; j < entry.getValue().size(); j++) {
					if (network.isLinked(entry.getValue().get(i), entry.getValue().get(j)))
						edgeCount++;
				}
			}

			lines.add(Component.text("Cluster ", NamedTextColor.DARK_AQUA).append(Component.text("#" + entry.getKey(), NamedTextColor.YELLOW)));
			lines.add(Component.text("- Nodes: ", NamedTextColor.GRAY).append(Component.text(entry.getValue().size(), NamedTextColor.AQUA)));
			lines.add(Component.text("- Edges: ", NamedTextColor.GRAY).append(Component.text(edgeCount, NamedTextColor.GOLD)));
			lines.add(Component.text("- Stability: ", NamedTextColor.GRAY)
					.append(Component.text(pulseScheduler.getClusterStability(entry.getKey()) + "/" + config.CLUSTER_MAX_STABILITY, NamedTextColor.LIGHT_PURPLE))
			);
		}

		lines.forEach(player::sendMessage);
	}

	@Override
	public @Nullable List<String> onTabComplete(@NotNull final CommandSender sender, @NotNull final Command command, @NotNull final String label, final @NotNull String @NotNull [] args) {
		final List<String> arguments = Arrays.asList("give", "inspect", "clusters", "debug", "reload");
		final List<String> completions = new ArrayList<>();

		if (args.length == 1) {
			for (final String s : arguments) {
				if (s.startsWith(args[0]))
					completions.add(s);
			}

		} else if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
			for (final Player player : Bukkit.getOnlinePlayers()) {
				if (player.getName().startsWith(args[1]))
					completions.add(player.getName());
			}
		}

		return completions;
	}
}
