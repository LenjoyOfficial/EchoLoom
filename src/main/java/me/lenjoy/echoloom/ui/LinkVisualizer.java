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
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Nullable;

import lombok.Getter;

public class LinkVisualizer {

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

	public void renderBeam(final World world, final BlockKey source, final BlockKey target, final Color color, final Collection<Player> players) {
		final Location sourcePos = new Location(world, source.x(), source.y(), source.z()).add(0.5, 0.5, 0.5);
		final Location targetPos = new Location(world, target.x(), target.y(), target.z()).add(0.5, 0.5, 0.5);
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
			final List<Player> players = new ArrayList<>();
			for (final UUID uuid : LinkVisualizer.this.players) {
				final Player player = Bukkit.getPlayer(uuid);

				if (player.isOnline())
					players.add(player);
			}

			final EchoLoomConfig config = EchoLoomPlugin.getConfiguration();
			final ResonanceNetwork network = EchoLoomPlugin.getResonanceNetwork();

			final List<Anchor> anchors = network.getAllAnchors();
			final int radius = config.LINK_VISUAL_RADIUS;

			for (int i = 0; i < anchors.size(); i++) {
				final Anchor anchor = anchors.get(i);
				final BlockKey pos = anchor.getPosition();
				final World world = Bukkit.getWorld(pos.worldId());

				for (final Anchor other : anchors.subList(i + 1, anchors.size())) {
					if (!network.isLinked(anchor, other))
						continue;

					final List<Player> nearby = new ArrayList<>();
					for (final Player player : players) {
						if (player.getLocation().distanceSquared(new Location(world, pos.x(), pos.y(), pos.z())) <= radius * radius)
							nearby.add(player);
					}

					final int d2 = (int) pos.distanceSquared(other.getPosition()) * 5;
					final WeightedGraph.Edge<Anchor> link = network.getLink(anchor, other);
					final int w2 = (int) (link.weight() * link.weight() * 5);
					final Color color = w2 > d2 ? Color.AQUA : w2 == d2 ? Color.WHITE : Color.YELLOW;

					renderBeam(world, anchor.getPosition(), other.getPosition(), color, nearby);
				}
			}
		}
	}
}
