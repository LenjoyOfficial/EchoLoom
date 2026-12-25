package me.lenjoy.echoloom.simulation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

import me.lenjoy.echoloom.EchoLoomPlugin;
import me.lenjoy.echoloom.model.Anchor;
import me.lenjoy.echoloom.model.AnchorRole;
import me.lenjoy.echoloom.model.ScheduledPulse;
import me.lenjoy.echoloom.network.ResonanceNetwork;
import me.lenjoy.echoloom.storage.EchoLoomConfig;
import me.lenjoy.echoloom.structure.WeightedGraph;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitTask;

import lombok.Getter;

public final class PulseEngine {

	@Getter
	private static final PulseEngine instance = new PulseEngine();

	private final Logger LOGGER = EchoLoomPlugin.getInstance().getLogger();

	private int waveCounter = 0;
	private final Map<Integer, BukkitTask> anchorCooldowns = new HashMap<>();

	// -----------------------------------------------------------------------------------
	// Stage 3.2
	// -----------------------------------------------------------------------------------

	public void emitTargeted(final Anchor source, final int frequency, final double amplitude) {
		if (source.getRole() == AnchorRole.RECEIVER || source.getRole() == AnchorRole.RELAY)
			throw new IllegalArgumentException("Receiver or relay " + source.getId() + " at " + source.getPosition() + " cannot emit a pulse");

		final ResonanceNetwork network = EchoLoomPlugin.getResonanceNetwork();
		final EchoLoomConfig config = EchoLoomPlugin.getConfiguration();
		final WeightedGraph.PathResult<Anchor> path = network.computePulsePath(source, frequency);
		if (path == null) {
			// Emit dissonant sound/particle
			return;
		}

		final Anchor next = path.path.get(1);
		final WeightedGraph.Edge<Anchor> edge = network.getLink(source, next);
		final double reducedAmplitude = amplitude - config.AMPLITUDE_DECAY_PER_WEIGHT * edge.weight();
		if (reducedAmplitude <= 0) {
			// Emit dissonant sound/particle
			return;
		}

		final int waveId = waveCounter++;
		final long currentTick = PulseScheduler.getInstance().getCurrentTick();
		final long arrivalTick = Math.round(currentTick + edge.delayTicks());

		final ScheduledPulse pulse = new ScheduledPulse(
				arrivalTick,
				waveId,
				path.path.getLast().getId(),
				source.getId(),
				next.getId(),
				network.getClusterId(source),
				frequency,
				reducedAmplitude,
				false,
				false,
				1,
				path.path,
				new ArrayList<>(List.of(source, next)),
				null
		);

		if (!PulseScheduler.getInstance().tryConsumeClusterBudget(pulse.clusterRootId()) || !PulseScheduler.getInstance().schedule(pulse))
			return;

		LOGGER.info("");
		LOGGER.info("Emitting pulse from anchor " + source.getId() + " at " + source.getPosition() + " with frequency " + frequency + " and amplitude " + reducedAmplitude +
				" at tick: " + currentTick + " arrival: " + arrivalTick);
		for (final Anchor anchor : path.path) {
			LOGGER.info("- " + anchor.getId());
		}

		source.setLastEmitTick(currentTick);

		anchorCooldowns.put(source.getId(), Bukkit.getScheduler().runTaskLater(EchoLoomPlugin.getInstance(), () -> anchorCooldowns.remove(source.getId()), config.EMITTER_COOLDOWN_TICKS));
	}

	public void emitBroadcast(final Anchor source, final int frequency, final double amplitude) {
		if (source.getRole() == AnchorRole.RECEIVER || source.getRole() == AnchorRole.RELAY)
			throw new IllegalArgumentException("Receiver or relay " + source.getId() + " at " + source.getPosition() + " cannot emit a pulse");

		final ResonanceNetwork network = EchoLoomPlugin.getResonanceNetwork();
		final EchoLoomConfig config = EchoLoomPlugin.getConfiguration();

		final int waveId = waveCounter++;
		final ArrayList<Anchor> visited = new ArrayList<>(List.of(source));
		final int clusterId = network.getClusterId(source);
		if (!PulseScheduler.getInstance().tryConsumeClusterBudget(clusterId))
			return;

		for (final Anchor neighbor : network.getLinkedAnchors(source)) {
			final WeightedGraph.Edge<Anchor> edge = network.getLink(source, neighbor);
			final double reducedAmplitude = amplitude - config.AMPLITUDE_DECAY_PER_WEIGHT * edge.weight();
			if (reducedAmplitude <= 0) {
				// Emit dissonant sound/particle
				continue;
			}

			final long currentTick = PulseScheduler.getInstance().getCurrentTick();
			final long arrivalTick = Math.round(currentTick + edge.delayTicks());

			visited.add(neighbor);
			final ScheduledPulse pulse = new ScheduledPulse(
					arrivalTick,
					waveId,
					neighbor.getId(),
					source.getId(),
					neighbor.getId(),
					clusterId,
					frequency,
					reducedAmplitude,
					true,
					false,
					1,
					List.of(source, neighbor),
					visited,
					null
			);

			if (!PulseScheduler.getInstance().schedule(pulse))
				break;

			LOGGER.info("");
			LOGGER.info("Broadcasting pulse from anchor " + source.getId() + " at " + source.getPosition() + " with frequency " + frequency + " and amplitude " + reducedAmplitude +
					" at tick: " + currentTick + " arrival: " + arrivalTick);

			source.setLastEmitTick(currentTick);
		}

		anchorCooldowns.put(source.getId(), Bukkit.getScheduler().runTaskLater(EchoLoomPlugin.getInstance(), () -> anchorCooldowns.remove(source.getId()), config.EMITTER_COOLDOWN_TICKS));
	}

	public boolean isOnCooldown(final Anchor anchor) {
		return anchorCooldowns.containsKey(anchor.getId());
	}

	public void stopAllCooldowns() {
		anchorCooldowns.values().forEach(cooldown -> cooldown.cancel());
		anchorCooldowns.clear();
	}
}
