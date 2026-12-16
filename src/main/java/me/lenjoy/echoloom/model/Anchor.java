package me.lenjoy.echoloom.model;

import me.lenjoy.echoloom.structure.BlockKey;
import me.lenjoy.echoloom.structure.RingBuffer;
import org.joml.Vector3d;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@Getter
public final class Anchor {
	private final int id;
	private final BlockKey position;
	private final AnchorRole role;

	private final FrequencyBand band = new FrequencyBand(0, 24);
	private int emitFrequency;
	private HarmonicAspect aspect;
	private Vector3d launchDirection;

	private long lastEmitTick;
	private RingBuffer<PulseRecord> pulseHistory;

}
