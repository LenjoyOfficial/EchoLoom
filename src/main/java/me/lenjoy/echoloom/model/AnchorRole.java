package me.lenjoy.echoloom.model;

import org.bukkit.Material;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum AnchorRole {
	CHIME_EMITTER(Material.NOTE_BLOCK),
	TOLL_EMITTER(Material.BELL),
	BULLSEYE_EMITTER(Material.TARGET),
	RELAY(Material.AMETHYST_BLOCK),
	RECEIVER(Material.LODESTONE);

	private final Material material;

	public static AnchorRole fromMaterial(final Material material) {
		for (final AnchorRole role : values())
			if (role.material == material)
				return role;

		return null;
	}
}
