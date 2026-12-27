package me.lenjoy.echoloom.ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import me.lenjoy.echoloom.EchoLoomPlugin;
import me.lenjoy.echoloom.model.Anchor;
import me.lenjoy.echoloom.network.ResonanceNetwork;
import me.lenjoy.echoloom.simulation.PulseScheduler;
import me.lenjoy.echoloom.storage.EchoLoomConfig;
import me.lenjoy.echoloom.structure.BlockKey;
import org.bukkit.Bukkit;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import lombok.Getter;

public final class ClusterHudManager {

	@Getter
	private static final ClusterHudManager instance = new ClusterHudManager();

	private final Map<Integer, BossBar> bossBars = new HashMap<>();
	private BukkitTask task = null;

	public void start() {
		task = new ClusterHudRunnable().runTaskTimer(EchoLoomPlugin.getInstance(), 0, 20);
	}

	public void stop() {
		clearAll();
		if (task != null)
			task.cancel();

		task = null;
	}

	public void updatePlayerHud(final Player player) {
		final ResonanceNetwork network = EchoLoomPlugin.getResonanceNetwork();
		final EchoLoomConfig config = EchoLoomPlugin.getConfiguration();
		final PulseScheduler pulseScheduler = PulseScheduler.getInstance();

		if (!EchoLoomPlugin.getInstance().isTuningFork(player.getInventory().getItemInMainHand())) {
			clearPlayer(player);
			return;
		}

		final Map<BlockKey, Anchor> anchors = network.queryRadius(player.getLocation(), 10);

		final List<Integer> closeClusters = new ArrayList<>();
		for (final Map.Entry<BlockKey, Anchor> entry : anchors.entrySet()) {
			final int clusterId = network.getClusterId(entry.getValue());
			final double stability = pulseScheduler.getClusterStability(clusterId);
			final BarColor color = stability >= 0.7 * config.CLUSTER_MAX_STABILITY ? BarColor.GREEN : stability >= 0.3 * config.CLUSTER_MAX_STABILITY ? BarColor.YELLOW : BarColor.RED;

			final BossBar bossBar = bossBars.computeIfAbsent(clusterId, id -> Bukkit.createBossBar("Cluster #" + clusterId, color, BarStyle.SOLID));
			if (!bossBar.getPlayers().contains(player))
				bossBar.addPlayer(player);

			closeClusters.add(clusterId);
		}

		for (final Map.Entry<Integer, BossBar> entry : bossBars.entrySet()) {
			final int clusterId = entry.getKey();
			final BossBar bossBar = entry.getValue();
			if (!closeClusters.contains(clusterId))
				bossBar.removePlayer(player);
		}
	}

	public void sendAnchorActionBar(final Player player, final Anchor anchor, final int clusterId) {
		if (EchoLoomPlugin.getInstance().isTuningFork(player.getInventory().getItemInMainHand()))
			player.sendActionBar(MessageFormatter.formatAnchorInfo(anchor, clusterId));
	}

	public void clearPlayer(final Player player) {
		for (final BossBar bossBar : bossBars.values()) {
			bossBar.removePlayer(player);
		}
	}

	public void clearAll() {
		for (final BossBar bossBar : bossBars.values()) {
			bossBar.removeAll();
		}
	}

	private final class ClusterHudRunnable extends BukkitRunnable {
		@Override
		public void run() {
			final ResonanceNetwork network = EchoLoomPlugin.getResonanceNetwork();
			final EchoLoomConfig config = EchoLoomPlugin.getConfiguration();
			final PulseScheduler pulseScheduler = PulseScheduler.getInstance();

			for (final Map.Entry<Integer, BossBar> entry : bossBars.entrySet()) {
				final BossBar bossBar = entry.getValue();
				final double stability = pulseScheduler.getClusterStability(entry.getKey());
				final BarColor color = stability >= 0.7 * config.CLUSTER_MAX_STABILITY ? BarColor.GREEN : stability >= 0.3 * config.CLUSTER_MAX_STABILITY ? BarColor.YELLOW : BarColor.RED;

				bossBar.setProgress(stability / config.CLUSTER_MAX_STABILITY);
				bossBar.setColor(color);
			}

			for (final Player player : Bukkit.getOnlinePlayers()) {
				final BlockKey blockKey = new BlockKey(player.getLocation());
				Anchor closest = null;
				double closestDistance = Double.MAX_VALUE;
				for (final Map.Entry<BlockKey, Anchor> entry : network.queryRadius(player.getLocation(), 5).entrySet()) {
					if (entry.getKey().distanceSquared(blockKey) < closestDistance) {
						closest = entry.getValue();
						closestDistance = entry.getKey().distanceSquared(blockKey);
					}
				}

				updatePlayerHud(player);
				if (closest != null)
					sendAnchorActionBar(player, closest, network.getClusterId(closest));
			}
		}
	}
}
