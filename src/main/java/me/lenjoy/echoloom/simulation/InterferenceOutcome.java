package me.lenjoy.echoloom.simulation;

import me.lenjoy.echoloom.model.PulseRecord;
import org.jetbrains.annotations.Nullable;

public record InterferenceOutcome(Type type, double resultingAmplitude, @Nullable PulseRecord pulseRecord) {

	public enum Type {
		NONE,
		CONSTRUCTIVE,
		DESTRUCTIVE
	}
}
