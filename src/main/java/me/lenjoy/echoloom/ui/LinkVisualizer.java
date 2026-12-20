package me.lenjoy.echoloom.ui;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.destroystokyo.paper.ParticleBuilder;
import me.lenjoy.echoloom.EchoLoomPlugin;
import me.lenjoy.echoloom.model.Anchor;
import me.lenjoy.echoloom.network.ResonanceNetwork;
import me.lenjoy.echoloom.storage.EchoLoomConfig;
import me.lenjoy.echoloom.structure.BlockKey;
import me.lenjoy.echoloom.structure.WeightedGraph;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Nullable;

import lombok.Getter;

public final class LinkVisualizer {

	@Getter
	private static final LinkVisualizer instance = new LinkVisualizer();

	private @Nullable BukkitTask visualizationTask = null;
	private final Set<UUID> players = new HashSet<>();

	public void start() {
		stop();
		visualizationTask = new VisualizerRunnable().runTaskTimer(EchoLoomPlugin.getInstance(), 0, EchoLoomPlugin.getConfiguration().LINK_VISUAL_INTERVAL_TICKS);
	}

	public void stop() {
		if (visualizationTask != null) {
			visualizationTask.cancel();
			visualizationTask = null;
		}

		players.clear();
	}

	public void togglePlayer(final UUID uuid) {
		if (!players.remove(uuid))
			players.add(uuid);
	}

	public boolean removePlayer(final UUID uuid) {
		if (!players.contains(uuid))
			return false;

		players.remove(uuid);
		return true;
	}

	public void renderBeam(final World world, final Anchor source, final Anchor target, final Color color, final Collection<Player> players) {
		final Location sourcePos = source.getBukkitLocation().add(0.5, 0.5, 0.5);
		final Location targetPos = target.getBukkitLocation().add(0.5, 0.5, 0.5);
		final Vector direction = targetPos.clone().subtract(sourcePos).toVector().normalize().multiply(EchoLoomPlugin.getConfiguration().LINK_PARTICLE_SPACING);

		final double n = sourcePos.distance(targetPos) / EchoLoomPlugin.getConfiguration().LINK_PARTICLE_SPACING;
		for (int i = 0; i < n; i++) {
			new ParticleBuilder(Particle.DUST)
					.receivers(players)
					.color(color)
					.location(sourcePos.add(direction))
					.spawn();
		}
	}

	private final class VisualizerRunnable extends BukkitRunnable {
		@Override
		public void run() {
			final List<Player> watchers = new ArrayList<>();
			for (final Player player : Bukkit.getOnlinePlayers()) {
				if (player != null && player.isOnline() && (players.contains(player.getUniqueId()) || EchoLoomPlugin.getInstance().isTuningFork(player.getInventory().getItem(EquipmentSlot.HAND))))
					watchers.add(player);
			}

			final EchoLoomConfig config = EchoLoomPlugin.getConfiguration();
			final ResonanceNetwork network = EchoLoomPlugin.getResonanceNetwork();

			final int radius = config.LINK_VISUAL_RADIUS;

			for (final Player player : watchers) {
				final List<Anchor> anchors = new ArrayList<>(network.queryRadius(player.getLocation(), radius).values());

				for (int i = 0; i < anchors.size(); i++) {
					final Anchor anchor = anchors.get(i);
					final BlockKey pos = anchor.getPosition();
					final World world = Bukkit.getWorld(pos.worldId());

					for (final Anchor other : anchors.subList(i + 1, anchors.size())) {
						if (!network.isLinked(anchor, other))
							continue;

						final double d2 = pos.distanceSquared(other.getPosition());
						final WeightedGraph.Edge<Anchor> link = network.getLink(anchor, other);
						final double w2 = link.weight() * link.weight();
						final Color color = Math.abs(w2 - d2) < 1 ? Color.WHITE : w2 > d2 ? Color.AQUA : Color.YELLOW;

						renderBeam(world, anchor, other, color, List.of(player));
					}
				}
			}
		}
	}
}
