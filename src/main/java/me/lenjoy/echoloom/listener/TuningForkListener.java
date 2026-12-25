package me.lenjoy.echoloom.listener;

import java.util.logging.Logger;

import me.lenjoy.echoloom.EchoLoomPlugin;
import me.lenjoy.echoloom.model.Anchor;
import me.lenjoy.echoloom.model.AnchorRole;
import me.lenjoy.echoloom.model.HarmonicAspect;
import me.lenjoy.echoloom.network.ResonanceNetwork;
import me.lenjoy.echoloom.structure.BlockKey;
import me.lenjoy.echoloom.ui.LinkVisualizer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public final class TuningForkListener implements Listener {

	private final Logger LOGGER = EchoLoomPlugin.getInstance().getLogger();

	@EventHandler
	public void onPlayerInteract(final PlayerInteractEvent event) {
		final ItemStack item = event.getItem();
		final Player player = event.getPlayer();
		if (item == null || event.getHand() != EquipmentSlot.HAND || !EchoLoomPlugin.getInstance().isTuningFork(item))
			return;

		event.setCancelled(true);
		final Block block = event.getClickedBlock();
		final ResonanceNetwork network = EchoLoomPlugin.getResonanceNetwork();

		if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {
			if (block == null || AnchorRole.fromMaterial(block.getBlockData().getMaterial()) == null)
				return;

			final BlockKey location = new BlockKey(block.getLocation());
			final Anchor anchor = network.getAnchorAt(location);

			if (player.isSneaking()) {
				if (anchor == null) {
					try {
						network.attuneAnchor(block);

						player.sendMessage(Component.text("Anchor attuned successfully!", NamedTextColor.GREEN));
						player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 1.0f);
						player.spawnParticle(Particle.HAPPY_VILLAGER, block.getLocation().add(0.5, 0.5, 0.5), 10, 0.5, 0.5, 0.5);

					} catch (final Exception e) {
						player.sendMessage(Component.text("Error occured while trying to attune anchor: " + e.getMessage(), NamedTextColor.RED));
						LOGGER.warning("Error occured while trying to attune anchor: " + e.getMessage());
						e.printStackTrace();
					}

				} else {
					try {
						network.unattuneAnchor(location);

						player.sendMessage(Component.text("Anchor unattuned successfully!", NamedTextColor.GREEN));
						player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 0.5f);
						player.spawnParticle(Particle.ANGRY_VILLAGER, block.getLocation().add(0.5, 0.5, 0.5), 10, 0.5, 0.5, 0.5);

					} catch (final Exception e) {
						player.sendMessage(Component.text("Error occured while trying to unattune anchor: " + e.getMessage(), NamedTextColor.RED));
						LOGGER.warning("Error occured while trying to unattune anchor: " + e.getMessage());
						e.printStackTrace();
					}
				}

			} else if (anchor != null && anchor.getRole() == AnchorRole.RECEIVER) {
				final HarmonicAspect nextAspect = anchor.getAspect().next();

				anchor.setAspect(nextAspect);
				player.sendMessage(Component.text("Receiver aspect switched to ", NamedTextColor.GREEN)
						.append(Component.text(nextAspect.name(), NamedTextColor.YELLOW)));
				player.playSound(event.getInteractionPoint(), Sound.UI_BUTTON_CLICK, 1, 2);
			}

		} else if (event.getAction() == Action.LEFT_CLICK_AIR) {
			LinkVisualizer.getInstance().togglePlayer(player.getUniqueId());
			player.sendMessage(Component.text("Toggled permanent beam visibility!", NamedTextColor.GREEN));
		}
	}

	@EventHandler
	public void onItemSwitch(final PlayerItemHeldEvent event) {
		final Player player = event.getPlayer();
		final ItemStack newItem = player.getInventory().getItem(event.getNewSlot());
		final ItemStack oldItem = player.getInventory().getItem(event.getPreviousSlot());

		if ((newItem != null && EchoLoomPlugin.getInstance().isTuningFork(newItem)) || (oldItem != null && EchoLoomPlugin.getInstance().isTuningFork(oldItem)))
			LinkVisualizer.getInstance().togglePlayer(player.getUniqueId());
	}

	@EventHandler
	public void onDisconnect(final PlayerQuitEvent event) {
		LinkVisualizer.getInstance().removePlayer(event.getPlayer().getUniqueId());
	}
}
