package me.lenjoy.echoloom.model;

import lombok.AllArgsConstructor;
import lombok.Getter;

@AllArgsConstructor
@Getter
public final class FrequencyBand {
	private int minFrequency;
	private int maxFrequency;

	public boolean accepts(final int frequency) {
		return frequency >= minFrequency && frequency <= maxFrequency;
	}

	public void shiftMin(final int amount) {
		minFrequency = Math.clamp(minFrequency + amount, 0, maxFrequency);
	}

	public void shiftMax(final int amount) {
		maxFrequency = Math.clamp(maxFrequency + amount, minFrequency, 24);
	}
}
