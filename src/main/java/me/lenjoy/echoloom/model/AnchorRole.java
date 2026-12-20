package me.lenjoy.echoloom.model;

import java.util.List;

import org.bukkit.Material;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum AnchorRole {
	CHIME_EMITTER(Material.NOTE_BLOCK),
	TOLL_EMITTER(Material.BELL),
	BULLSEYE_EMITTER(Material.TARGET),
	RELAY(Material.AMETHYST_BLOCK),
	RECEIVER(List.of(Material.LODESTONE, Material.COPPER_BULB));

	private final List<Material> materials;

	AnchorRole(final Material material) {
		this(List.of(material));
	}

	public static AnchorRole fromMaterial(final Material material) {
		for (final AnchorRole role : values())
			if (role.materials.contains(material))
				return role;

		return null;
	}
}
