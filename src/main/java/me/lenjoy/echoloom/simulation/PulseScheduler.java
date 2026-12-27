package me.lenjoy.echoloom.simulation;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

import me.lenjoy.echoloom.EchoLoomPlugin;
import me.lenjoy.echoloom.model.Anchor;
import me.lenjoy.echoloom.model.AnchorRole;
import me.lenjoy.echoloom.model.ClusterStability;
import me.lenjoy.echoloom.model.PulseRecord;
import me.lenjoy.echoloom.model.ScheduledPulse;
import me.lenjoy.echoloom.network.ResonanceNetwork;
import me.lenjoy.echoloom.storage.EchoLoomConfig;
import me.lenjoy.echoloom.structure.BinaryMinHeap;
import me.lenjoy.echoloom.structure.WeightedGraph;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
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

			if (pulse.arrivalTick() > currentTick)
				break;

			pulseHeap.pop();
			cluster.decrementActive();
			if (pulse.sourceRecord() != null && pulse.sourceRecord().isConsumed()) {
				LOGGER.info("Skipping pulse from wave " + pulse.waveId() + " (consumed by interference at anchor " + pulse.previousAnchorId() + ")");
				continue;
			}

			LOGGER.info("Processing pulse to target " + pulse.targetAnchorId() + " with frequency " + pulse.frequency() + " and amplitude " + pulse.amplitude());

			if (pulse.hopCount() > config.MAX_HOPS) {
				final Anchor last = pulse.plannedPath().getLast();
				final World world = Bukkit.getWorld(last.getPosition().worldId());

				playHopFeedback(world, last, pulse);
				continue;
			}

			if (!pulse.broadcast() && pulse.visitedAnchors().size() == pulse.plannedPath().size()) {
				// Completed the path
				final Anchor last = pulse.plannedPath().getLast();
				final World world = Bukkit.getWorld(last.getPosition().worldId());

				playHopFeedback(world, last, pulse);
				if (last.getRole() == AnchorRole.RECEIVER) {
					ReceiverEffectExecutor.execute(last, pulse);
					last.getPulseHistory().add(new PulseRecord(currentTick, pulse.waveId(), pulse.frequency(), pulse.amplitude(), pulse.overdrive()));
				}

				LOGGER.info("Emitted pulse finished path at tick: " + currentTick);
				continue;
			}

			handlePulseArrival(pulse);
		}

		if (currentTick % 20 == 0) {
			for (final Map.Entry<Integer, ClusterStability> entry : clusterStabilities.entrySet()) {
				final ClusterStability cluster = entry.getValue();

				cluster.regenerate(config.REGEN_PER_SECOND);
				LOGGER.info("Cluster " + entry.getKey() + " stability: " + cluster.getStability() + "/" + config.CLUSTER_MAX_STABILITY);
			}

			final ResonanceNetwork network = EchoLoomPlugin.getResonanceNetwork();
			clusterStabilities.entrySet().removeIf(entry ->
					{
						final ClusterStability stability = entry.getValue();
						return network.getClusterAnchors(entry.getKey()).isEmpty() || (stability.getActivePulses() <= 0 && stability.getStability() == config.CLUSTER_MAX_STABILITY);
					}
			);
		}
	}

	public boolean schedule(final ScheduledPulse pulse) {
		if (pulseHeap.size() >= EchoLoomPlugin.getConfiguration().MAX_QUEUED_PULSES)
			return false;

		pulseHeap.push(pulse);
		getCluster(pulse.clusterRootId()).incrementActive();
		return true;
	}

	public double getClusterStability(final int clusterId) {
		return clusterStabilities.containsKey(clusterId) ? clusterStabilities.get(clusterId).getStability() : EchoLoomPlugin.getConfiguration().CLUSTER_MAX_STABILITY;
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

	private void handlePulseArrival(final ScheduledPulse pulse) {
		final ResonanceNetwork network = EchoLoomPlugin.getResonanceNetwork();

		final Anchor currentAnchor = network.getAnchorById(pulse.nextAnchorId());
		if (currentAnchor == null)
			return;

		final World world = Bukkit.getWorld(currentAnchor.getPosition().worldId());
		if (!currentAnchor.getBukkitLocation().isChunkLoaded())
			return;

		if (currentAnchor.getRole() == AnchorRole.RECEIVER)
			ReceiverEffectExecutor.execute(currentAnchor, pulse);
		else if (pulse.broadcast())
			forwardBroadcast(pulse.plannedPath().getLast(), pulse);
		else
			forwardTargeted(currentAnchor, pulse);

		playHopFeedback(world, currentAnchor, pulse);
	}

	private void forwardTargeted(final Anchor source, final ScheduledPulse pulse) {
		final EchoLoomConfig config = EchoLoomPlugin.getConfiguration();
		final ResonanceNetwork network = EchoLoomPlugin.getResonanceNetwork();

		final InterferenceOutcome result = InterferenceResolver.resolve(source, pulse, currentTick);
		final boolean overdrive = result.type() == InterferenceOutcome.Type.CONSTRUCTIVE || pulse.overdrive();
		if (result.type() == InterferenceOutcome.Type.DESTRUCTIVE)
			return;

		final List<Anchor> visited = pulse.visitedAnchors();
		if (visited.size() >= pulse.plannedPath().size())
			return;

		final Anchor nextAnchor = pulse.plannedPath().get(visited.size());
		final WeightedGraph.Edge<Anchor> nextEdge = network.getLink(source, nextAnchor);

		if (nextEdge == null || network.getAnchorById(nextAnchor.getId()) == null || !nextAnchor.getBukkitLocation().isChunkLoaded())
			return;

		final long arrivalTick = currentTick + nextEdge.delayTicks();
		final double reducedAmplitude = result.resultingAmplitude() - config.AMPLITUDE_DECAY_PER_WEIGHT * nextEdge.weight();
		if (reducedAmplitude <= 0) {
			// Emit dissonant sound/particle
			return;
		}

		visited.add(nextAnchor);
		final int targetAnchorId = pulse.targetAnchorId();
		final List<Anchor> plannedPath = pulse.plannedPath();
		final ScheduledPulse newPulse = new ScheduledPulse(
				arrivalTick,
				pulse.waveId(),
				targetAnchorId,
				source.getId(),
				nextAnchor.getId(),
				pulse.clusterRootId(),
				pulse.frequency(),
				reducedAmplitude,
				pulse.broadcast(),
				overdrive,
				pulse.hopCount() + 1,
				plannedPath,
				visited,
				result.pulseRecord()
		);

		if (!schedule(newPulse))
			return;

		source.setLastEmitTick(currentTick);
		LOGGER.info("Advancing pulse from anchor " + source.getId() + " at tick: " + currentTick + " arrival: " + arrivalTick);
	}

	private void forwardBroadcast(final Anchor source, final ScheduledPulse pulse) {
		final EchoLoomConfig config = EchoLoomPlugin.getConfiguration();
		final ResonanceNetwork network = EchoLoomPlugin.getResonanceNetwork();

		final List<Anchor> visited = pulse.visitedAnchors();
		final InterferenceOutcome result = InterferenceResolver.resolve(source, pulse, currentTick);
		final boolean overdrive = result.type() == InterferenceOutcome.Type.CONSTRUCTIVE || pulse.overdrive();
		if (result.type() == InterferenceOutcome.Type.DESTRUCTIVE)
			return;

		int n = 0;
		for (final Anchor nextAnchor : network.getLinkedAnchors(source)) {
			if (visited.contains(nextAnchor))
				continue;

			final WeightedGraph.Edge<Anchor> nextEdge = network.getLink(source, nextAnchor);

			if (nextEdge == null || network.getAnchorById(nextAnchor.getId()) == null || !nextAnchor.getBukkitLocation().isChunkLoaded())
				continue;

			final long arrivalTick = currentTick + nextEdge.delayTicks();
			final double reducedAmplitude = result.resultingAmplitude() - config.AMPLITUDE_DECAY_PER_WEIGHT * nextEdge.weight();
			if (reducedAmplitude <= 0) {
				// Emit dissonant sound/particle
				continue;
			}

			visited.add(nextAnchor);
			final ScheduledPulse newPulse = new ScheduledPulse(
					arrivalTick,
					pulse.waveId(),
					nextAnchor.getId(),
					source.getId(),
					nextAnchor.getId(),
					pulse.clusterRootId(),
					pulse.frequency(),
					reducedAmplitude,
					pulse.broadcast(),
					overdrive,
					pulse.hopCount() + 1,
					List.of(source, nextAnchor),
					visited,
					result.pulseRecord()
			);

			if (!schedule(newPulse))
				continue;

			source.setLastEmitTick(currentTick);
			n++;
			LOGGER.info("Advancing broadcast pulse from anchor " + source.getId() + " at tick: " + currentTick + " arrival: " + arrivalTick);
		}

		if (n == 0) {
			LOGGER.info("Broadcast pulse finished path at tick: " + currentTick);
		}
	}

	private void playHopFeedback(final World world, final Anchor anchor, final ScheduledPulse pulse) {
		final Anchor previous = EchoLoomPlugin.getResonanceNetwork().getAnchorById(pulse.previousAnchorId());
		if (previous == null)
			return;

		final Location diff = anchor.getBukkitLocation().subtract(previous.getBukkitLocation());
		final Vector direction = diff.toVector().normalize();

		final Location particlePos = anchor.getBukkitLocation().add(0.5, 0.5, 0.5).subtract(direction.multiply(2));
		for (int i = 0; i < 20; i++) {
			world.spawnParticle(Particle.HAPPY_VILLAGER, particlePos.add(direction.clone().multiply(1 / 20d)), 1);
		}

		//world.spawnParticle(Particle.SNOWFLAKE, anchor.getBukkitLocation().add(0.5, 0.5, 0.5), 10, 0, 0, 0, 0.1);
		world.playSound(anchor.getBukkitLocation(), Sound.ENTITY_CHICKEN_EGG, SoundCategory.BLOCKS, 1, 0.5f + pulse.frequency() * (1.5f / 25));
	}
}
