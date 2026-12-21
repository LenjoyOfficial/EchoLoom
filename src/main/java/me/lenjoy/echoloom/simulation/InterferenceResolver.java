package me.lenjoy.echoloom.simulation;

import java.util.Objects;

import me.lenjoy.echoloom.EchoLoomPlugin;
import me.lenjoy.echoloom.model.Anchor;
import me.lenjoy.echoloom.model.AnchorRole;
import me.lenjoy.echoloom.model.PulseRecord;
import me.lenjoy.echoloom.model.ScheduledPulse;
import me.lenjoy.echoloom.storage.EchoLoomConfig;
import org.apache.commons.lang3.RandomUtils;
import org.bukkit.Bukkit;
import org.bukkit.Note;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;

public final class InterferenceResolver {

	public static InterferenceOutcome resolve(final Anchor anchor, final ScheduledPulse pulse, final long currentTick) {
		if (anchor.getRole() != AnchorRole.RELAY)
			return new InterferenceOutcome(InterferenceOutcome.Type.NONE, 0, null);

		final EchoLoomConfig config = EchoLoomPlugin.getConfiguration();
		final World world = Objects.requireNonNull(Bukkit.getWorld(anchor.getPosition().worldId()));

		for (int i = anchor.getPulseHistory().size() - 1; i >= 0; i--) {
			final PulseRecord pulseRecord = anchor.getPulseHistory().get(i);

			if (Math.abs(currentTick - pulseRecord.getArrivalTick()) > config.INTERFERENCE_WINDOW_TICKS)
				break;
			if (pulseRecord.isConsumed() || pulseRecord.getWaveId() == pulse.waveId())
				continue;

			// Check constructive or destructive
			final Note note = new Note(pulse.frequency());
			final Note lastNote = new Note(pulseRecord.getFrequency());
			if (note.getTone() == lastNote.getTone()) {
				// Overdrive
				pulseRecord.markConsumed();

				world.playSound(anchor.getBukkitLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.BLOCKS, 1, 1);
				for (int j = 0; j < 1; j++) {
					world.spawnParticle(Particle.SNOWFLAKE, anchor.getBukkitLocation().add(0.5, 0.5, 0.5), 30, 0, 0, 0, 0.2);
				}

				return new InterferenceOutcome(InterferenceOutcome.Type.CONSTRUCTIVE, pulse.amplitude() * config.CONSTRUCTIVE_INTERFERENCE_MULTIPLIER, null);

			} else if (Math.abs(note.getTone().getId(true) - lastNote.getTone().getId(true)) <= config.DISSONANCE_MAX_SEMITONES) {
				// Destructive
				pulseRecord.markConsumed();

				world.playSound(anchor.getBukkitLocation(), Sound.BLOCK_LAVA_EXTINGUISH, SoundCategory.BLOCKS, 1, 1);
				for (int j = 0; j < 10; j++) {
					world.spawnParticle(Particle.LARGE_SMOKE, anchor.getBukkitLocation().add(RandomUtils.nextFloat(0, 1), 0.5, RandomUtils.nextFloat(0, 1)), 0, 0, 0.01, 0, 1);
				}

				return new InterferenceOutcome(InterferenceOutcome.Type.DESTRUCTIVE, 0, null);
			}
		}

		final PulseRecord pulseRecord = new PulseRecord(
				currentTick,
				pulse.waveId(),
				pulse.frequency(),
				pulse.amplitude(),
				false
		);
		anchor.getPulseHistory().add(pulseRecord);

		return new InterferenceOutcome(InterferenceOutcome.Type.NONE, pulse.amplitude(), pulseRecord);
	}
}
