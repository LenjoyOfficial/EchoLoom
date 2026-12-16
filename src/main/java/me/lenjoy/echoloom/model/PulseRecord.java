package me.lenjoy.echoloom.model;

import lombok.Getter;

@Getter
public final class PulseRecord {

	private long arrivalTick;
	private int waveId;
	private int frequency;
	private int amplitude;
	private boolean overdrive;
	private boolean consumed = false;

	public void markConsumed() {
		consumed = true;
	}
}
