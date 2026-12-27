package me.lenjoy.echoloom.ui;

import me.lenjoy.echoloom.structure.BlockKey;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

@RequiredArgsConstructor
public final class AnchorTunerHolder implements InventoryHolder {

	@Getter
	private final BlockKey anchorKey;

	@Getter
	@Setter
	private Inventory inventory;
}
