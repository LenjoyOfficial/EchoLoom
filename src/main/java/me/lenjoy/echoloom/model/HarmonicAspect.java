package me.lenjoy.echoloom.model;

public enum HarmonicAspect {
	KINETIC,
	MENDING,
	WARDING,
	BEACON;

	public HarmonicAspect next() {
		return values()[(ordinal() + 1) % values().length];
	}
}
