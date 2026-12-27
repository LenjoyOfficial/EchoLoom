package me.lenjoy.echoloom.model;

import org.bukkit.Material;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@Getter
public enum HarmonicAspect {
	KINETIC(Material.WIND_CHARGE),
	MENDING(Material.TOTEM_OF_UNDYING),
	WARDING(Material.NETHERITE_SWORD),
	BEACON(Material.OAK_SIGN);

	private final Material material;

	public HarmonicAspect next() {
		return values()[(ordinal() + 1) % values().length];
	}
}
