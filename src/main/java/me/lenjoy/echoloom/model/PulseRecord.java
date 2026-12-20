package me.lenjoy.echoloom.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@Getter
public final class PulseRecord {

	private final long arrivalTick;
	private final int waveId;
	private final int frequency;
	private final double amplitude;
	private final boolean overdrive;
	private boolean consumed = false;

	public void markConsumed() {
		consumed = true;
	}
}
