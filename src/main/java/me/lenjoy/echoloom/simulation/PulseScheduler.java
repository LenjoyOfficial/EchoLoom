package me.lenjoy.echoloom.simulation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

import me.lenjoy.echoloom.EchoLoomPlugin;
import me.lenjoy.echoloom.model.Anchor;
import me.lenjoy.echoloom.model.ClusterStability;
import me.lenjoy.echoloom.model.ScheduledPulse;
import me.lenjoy.echoloom.network.ResonanceNetwork;
import me.lenjoy.echoloom.storage.EchoLoomConfig;
import me.lenjoy.echoloom.structure.BinaryMinHeap;
import me.lenjoy.echoloom.structure.BlockKey;
import me.lenjoy.echoloom.structure.WeightedGraph;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Nullable;

import lombok.Getter;

public final class PulseScheduler {

	@Getter
	private static final PulseScheduler instance = new PulseScheduler();

	private final Logger LOGGER = EchoLoomPlugin.getInstance().getLogger();

	private final BinaryMinHeap<ScheduledPulse> pulseHeap = new BinaryMinHeap<>(Comparator.comparingLong(ScheduledPulse::arrivalTick));

	private final Map<Integer, ClusterStability> clusterStabilities = new HashMap<>();
	private @Nullable BukkitTask pulseTask = null;
	@Getter
	private long currentTick = 0;

	// -----------------------------------------------------------------------------------
	// Stage 3.1
	// -----------------------------------------------------------------------------------

	public void start() {
		stop();
		pulseTask = Bukkit.getScheduler().runTaskTimer(EchoLoomPlugin.getInstance(), this::tick, 0, 1);
	}

	public void stop() {
		if (pulseTask != null) {
			pulseTask.cancel();
			pulseTask = null;
		}

		pulseHeap.clear();
		clusterStabilities.clear();
	}

	public void tick() {
		currentTick++;

		final EchoLoomConfig config = EchoLoomPlugin.getConfiguration();
		for (int i = 0; i < config.MAX_PULSES_PER_TICK; i++) {
			if (pulseHeap.size() == 0)
				break;

			final ScheduledPulse pulse = pulseHeap.peekMinimum();
			final ClusterStability cluster = getCluster(pulse.clusterRootId());

			if (pulse.arrivalTick() > currentTick || !tryConsumeClusterBudget(pulse.clusterRootId()))
				break;

			pulseHeap.pop();
			LOGGER.info("Processing pulse to target " + pulse.targetAnchorId() + " with frequency " + pulse.frequency() + " and amplitude " + pulse.amplitude());

			final ResonanceNetwork network = EchoLoomPlugin.getResonanceNetwork();

			// Process pulse
			if (pulse.visitedAnchors().size() == pulse.plannedPath().size() - 1) {
				// Completed the path
				cluster.decrementActive();

				LOGGER.info("Emitted pulse finished path at tick: " + currentTick);

				playPopEffect(pulse.plannedPath().getLast(), pulse, network);
				continue;
			}

			if (pulse.waveId() < 0) {
				final List<Anchor> planned = pulse.plannedPath();
				final List<Anchor> visited = pulse.visitedAnchors();
				final Anchor current = planned.get(visited.size());
				final WeightedGraph.Edge<Anchor> nextEdge = network.getLink(current, planned.get(visited.size() + 1));

				if (network.getAnchorById(current.getId()) == null || !current.getBukkitLocation().isChunkLoaded())
					continue;

				final long arrivalTick = currentTick + nextEdge.delayTicks();
				final double reducedAmplitude = pulse.amplitude() - config.AMPLITUDE_DECAY_PER_WEIGHT * nextEdge.weight();

				visited.add(current);
				final ScheduledPulse newPulse = new ScheduledPulse(arrivalTick, pulse.waveId(), pulse.targetAnchorId(), current.getId(), pulse.clusterRootId(),
						pulse.frequency(), reducedAmplitude, pulse.overdrive(), pulse.hopCount() + 1, pulse.plannedPath(), visited);

				pulseHeap.push(newPulse);
				LOGGER.info("Advancing pulse from anchor " + current.getId() + " at tick: " + currentTick + " arrival: " + arrivalTick);

				playPopEffect(current, pulse, network);

			} else {
				final List<Anchor> visited = pulse.visitedAnchors();
				final Anchor current = network.getAnchorById(pulse.targetAnchorId());

				if (current == null || !current.getBukkitLocation().isChunkLoaded())
					continue;

				visited.add(current);
				int n = 0;
				for (final Anchor neighbor : network.getLinkedAnchors(current)) {
					if (visited.contains(neighbor))
						continue;

					final WeightedGraph.Edge<Anchor> nextEdge = network.getLink(current, neighbor);
					final long arrivalTick = currentTick + nextEdge.delayTicks();
					final double reducedAmplitude = pulse.amplitude() - config.AMPLITUDE_DECAY_PER_WEIGHT * nextEdge.weight();

					final ScheduledPulse newPulse = new ScheduledPulse(arrivalTick, pulse.waveId(), neighbor.getId(), current.getId(), pulse.clusterRootId(),
							pulse.frequency(), reducedAmplitude, pulse.overdrive(), pulse.hopCount() + 1, List.of(neighbor), new ArrayList<>(visited));

					pulseHeap.push(newPulse);
					cluster.incrementActive();
					n++;
					LOGGER.info("Advancing broadcast pulse from anchor " + current.getId() + " at tick: " + currentTick + " arrival: " + arrivalTick);
				}

				if (n == 0) {
					cluster.decrementActive();
					LOGGER.info("Broadcast pulse finished path at tick: " + currentTick);
				}

				playPopEffect(current, pulse, network);
			}
		}

		if (currentTick % 20 == 0)
			for (final Map.Entry<Integer, ClusterStability> entry : clusterStabilities.entrySet()) {
				final ClusterStability cluster = entry.getValue();

				cluster.regenerate(config.REGEN_PER_SECOND);
				LOGGER.info("Cluster stability: " + cluster.getStability() + "/" + config.CLUSTER_MAX_STABILITY);

				if (cluster.getActivePulses() <= 0 && cluster.getStability() == config.CLUSTER_MAX_STABILITY) {
					clusterStabilities.remove(entry.getKey());
					LOGGER.info("Cluster stabilized with stability " + cluster.getStability() + ", removing");
				}
			}
	}

	public boolean schedule(final ScheduledPulse pulse) {
		if (pulseHeap.size() > EchoLoomPlugin.getConfiguration().MAX_QUEUED_PULSES)
			return false;

		pulseHeap.push(pulse);
		getCluster(pulse.clusterRootId()).incrementActive();
		return true;
	}

	public double getClusterStability(final int clusterId) {
		return clusterStabilities.computeIfAbsent(clusterId, id -> new ClusterStability(EchoLoomPlugin.getConfiguration(), id)).getStability();
	}

	public boolean tryConsumeClusterBudget(final int clusterId) {
		final ClusterStability cluster = getCluster(clusterId);
		if (!cluster.canEmit())
			return false;

		cluster.consumeEmission();
		return true;
	}

	private ClusterStability getCluster(final int clusterId) {
		return clusterStabilities.computeIfAbsent(clusterId, id -> new ClusterStability(EchoLoomPlugin.getConfiguration(), id));
	}

	// -----------------------------------------------------------------------------------
	// Stage 3.3
	// -----------------------------------------------------------------------------------

	private void playPopEffect(final Anchor anchor, final ScheduledPulse pulse, final ResonanceNetwork network) {
		final Anchor previous = network.getAnchorById(pulse.previousAnchorId());
		final BlockKey pos = anchor.getPosition();
		final World world = Bukkit.getWorld(pos.worldId());

		final Location diff = anchor.getBukkitLocation().subtract(previous.getBukkitLocation());
		final Vector direction = diff.toVector().normalize();

		final Location particlePos = anchor.getBukkitLocation().add(0.5, 0.5, 0.5).subtract(direction.multiply(2));
		for (int i = 0; i < 20; i++) {
			world.spawnParticle(Particle.FLAME, particlePos.add(direction.clone().multiply(1 / 20d)), 1, 0, 0, 0, 0);
		}

		world.spawnParticle(Particle.SNOWFLAKE, anchor.getBukkitLocation().add(0.5, 0.5, 0.5), 10, 0, 0, 0, 0.1);
		world.playSound(anchor.getBukkitLocation(), Sound.ENTITY_CHICKEN_EGG, 1, 0.5f + pulse.frequency() * (1.5f / 25));
	}
}
