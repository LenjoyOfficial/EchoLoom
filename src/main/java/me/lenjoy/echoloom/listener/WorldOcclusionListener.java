package me.lenjoy.echoloom.listener;

import com.destroystokyo.paper.event.block.BlockDestroyEvent;
import me.lenjoy.echoloom.EchoLoomPlugin;
import me.lenjoy.echoloom.network.ResonanceNetwork;
import me.lenjoy.echoloom.structure.BlockKey;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;

public final class WorldOcclusionListener implements Listener {

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onBlockPlace(final BlockPlaceEvent event) {
		final Block block = event.getBlock();
		Bukkit.getScheduler().runTask(EchoLoomPlugin.getInstance(), () -> EchoLoomPlugin.getResonanceNetwork().handleBlockChanged(block.getWorld(), new BlockKey(block.getLocation())));
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onBlockBreak(final BlockBreakEvent event) {
		final Block block = event.getBlock();
		Bukkit.getScheduler().runTask(EchoLoomPlugin.getInstance(), () -> EchoLoomPlugin.getResonanceNetwork().handleBlockChanged(block.getWorld(), new BlockKey(block.getLocation())));
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onBlockDestroy(final BlockDestroyEvent event) {
		final Block block = event.getBlock();
		Bukkit.getScheduler().runTask(EchoLoomPlugin.getInstance(), () -> EchoLoomPlugin.getResonanceNetwork().handleBlockChanged(block.getWorld(), new BlockKey(block.getLocation())));
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onBlockExplode(final BlockExplodeEvent event) {
		final ResonanceNetwork network = EchoLoomPlugin.getResonanceNetwork();
		final Block block = event.getBlock();
		network.handleBlockChanged(block.getWorld(), new BlockKey(block.getLocation()));

		for (final Block exploded : event.blockList()) {
			network.handleBlockChanged(exploded.getWorld(), new BlockKey(exploded.getLocation()));
		}
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onEntityExplode(final EntityExplodeEvent event) {
		Bukkit.getScheduler().runTask(EchoLoomPlugin.getInstance(), () -> {
			for (final Block exploded : event.blockList()) {
				EchoLoomPlugin.getResonanceNetwork().handleBlockChanged(exploded.getWorld(), new BlockKey(exploded.getLocation()));
			}
		});
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onPistonExtend(final BlockPistonExtendEvent event) {
		final ResonanceNetwork network = EchoLoomPlugin.getResonanceNetwork();
		final Block block = event.getBlock();

		Bukkit.getScheduler().runTask(EchoLoomPlugin.getInstance(), () -> {
			network.handleBlockChanged(block.getWorld(), new BlockKey(block.getRelative(event.getDirection()).getLocation()));

			for (final Block affected : event.getBlocks()) {
				network.handleBlockChanged(affected.getWorld(), new BlockKey(affected.getLocation()));
			}
		});
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onPistonRetract(final BlockPistonRetractEvent event) {
		final ResonanceNetwork network = EchoLoomPlugin.getResonanceNetwork();
		final Block block = event.getBlock();

		Bukkit.getScheduler().runTask(EchoLoomPlugin.getInstance(), () -> {
			network.handleBlockChanged(block.getWorld(), new BlockKey(block.getRelative(event.getDirection().getOppositeFace()).getLocation()));

			for (final Block affected : event.getBlocks()) {
				network.handleBlockChanged(affected.getWorld(), new BlockKey(affected.getRelative(event.getDirection()).getLocation()));
			}
		});
	}

	private boolean isAnchor(final Block block) {
		final BlockKey location = new BlockKey(block.getLocation());
		final ResonanceNetwork network = EchoLoomPlugin.getResonanceNetwork();

		return network.getAnchorAt(location) != null;
	}
}
