package me.lenjoy.echoloom.listener;

import me.lenjoy.echoloom.EchoLoomPlugin;
import me.lenjoy.echoloom.model.Anchor;
import me.lenjoy.echoloom.model.AnchorRole;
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
import org.bukkit.inventory.ItemStack;

public final class TuningForkListener implements Listener {

	@EventHandler
	public void onPlayerInteract(final PlayerInteractEvent event) {
		final ItemStack item = event.getItem();
		final Player player = event.getPlayer();
		if (item == null || event.getAction() != Action.RIGHT_CLICK_BLOCK || !player.isSneaking() || !EchoLoomPlugin.getInstance().isTuningFork(item))
			return;

		final Block block = event.getClickedBlock();
		if (block == null || AnchorRole.fromMaterial(block.getBlockData().getMaterial()) == null)
			return;

		final ResonanceNetwork network = EchoLoomPlugin.getResonanceNetwork();
		final BlockKey location = new BlockKey(block.getLocation());
		final Anchor anchor = network.getAnchorAt(location);
		if (anchor == null) {
			try {
				network.attuneAnchor(block);

				player.sendMessage(Component.text("Anchor attuned successfully!", NamedTextColor.GREEN));
				player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 1.0f);
				player.spawnParticle(Particle.HAPPY_VILLAGER, block.getLocation().add(0.5, 0.5, 0.5), 10, 0.5, 0.5, 0.5);

			} catch (final Exception e) {
				player.sendMessage(Component.text("Error occured while trying to attune anchor: " + e.getMessage(), NamedTextColor.RED));
			}

		} else {
			try {
				network.unattuneAnchor(location);

				player.sendMessage(Component.text("Anchor unattuned successfully!", NamedTextColor.GREEN));
				player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 0.5f);
				player.spawnParticle(Particle.ANGRY_VILLAGER, block.getLocation().add(0.5, 0.5, 0.5), 10, 0.5, 0.5, 0.5);

			} catch (final Exception e) {
				player.sendMessage(Component.text("Error occured while trying to unattune anchor: " + e.getMessage(), NamedTextColor.RED));
			}
		}
	}

	@EventHandler
	public void onItemSwitch(PlayerItemHeldEvent event) {
		final Player player = event.getPlayer();
		final ItemStack newItem = player.getInventory().getItem(event.getNewSlot());
		final ItemStack oldItem = player.getInventory().getItem(event.getPreviousSlot());

		if ((newItem != null && EchoLoomPlugin.getInstance().isTuningFork(newItem)) || (oldItem != null && EchoLoomPlugin.getInstance().isTuningFork(oldItem)))
			LinkVisualizer.getInstance().togglePlayer(player.getUniqueId());
	}

	@EventHandler
	public void onDisconnect(PlayerQuitEvent event) {
		LinkVisualizer.getInstance().removePlayer(event.getPlayer().getUniqueId());
	}
}
