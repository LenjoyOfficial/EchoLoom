package me.lenjoy.echoloom.listener;

import java.util.logging.Logger;

import me.lenjoy.echoloom.EchoLoomPlugin;
import me.lenjoy.echoloom.ui.AnchorTunerGui;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;

public final class TunerGuiListener implements Listener {

	private final Logger LOGGER = EchoLoomPlugin.getInstance().getLogger();

	@EventHandler
	public void onInventoryClick(final InventoryClickEvent event) {
		final HumanEntity clicked = event.getWhoClicked();
		final Inventory inventory = event.getClickedInventory();
		if (!(clicked instanceof final Player player) || inventory == null || inventory.getType() != InventoryType.CHEST)
			return;

		final AnchorTunerGui tunerGui = AnchorTunerGui.getInstance();
		if (!tunerGui.isViewing(player))
			return;

		event.setCancelled(true);

		final ClickType click = event.getClick();
		if (!click.isKeyboardClick() && !click.isCreativeAction() && click != ClickType.DOUBLE_CLICK)
			try {
				tunerGui.handleClick(player, event.getSlot(), click);

			} catch (final Exception e) {
				LOGGER.info("Error occured while handling click for anchor tuning menu: " + e.getMessage());
				e.printStackTrace();
			}
	}

	@EventHandler
	public void onInventoryClose(final InventoryCloseEvent event) {
		final HumanEntity humanEntity = event.getPlayer();
		if (!(humanEntity instanceof final Player player))
			return;

		final AnchorTunerGui tunerGui = AnchorTunerGui.getInstance();
		if (tunerGui.isViewing(player))
			tunerGui.removeViewer(player);
	}
}
