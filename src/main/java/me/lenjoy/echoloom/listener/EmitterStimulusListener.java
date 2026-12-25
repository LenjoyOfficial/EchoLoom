package me.lenjoy.echoloom.listener;

import io.papermc.paper.event.block.TargetHitEvent;
import me.lenjoy.echoloom.EchoLoomPlugin;
import me.lenjoy.echoloom.model.Anchor;
import me.lenjoy.echoloom.model.AnchorRole;
import me.lenjoy.echoloom.network.ResonanceNetwork;
import me.lenjoy.echoloom.simulation.PulseEngine;
import me.lenjoy.echoloom.structure.BlockKey;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BellRingEvent;
import org.bukkit.event.block.NotePlayEvent;

public final class EmitterStimulusListener implements Listener {

	// -----------------------------------------------------------------------------------
	// Stage 3.2
	// -----------------------------------------------------------------------------------

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onNotePlay(final NotePlayEvent event) {
		final Block block = event.getBlock();
		final ResonanceNetwork network = EchoLoomPlugin.getResonanceNetwork();
		final Anchor anchor = network.getAnchorAt(new BlockKey(block.getLocation()));
		if (anchor == null)
			return;

		final PulseEngine engine = PulseEngine.getInstance();
		final byte note = event.getNote().getId();

		anchor.setEmitFrequency(note);
		if (!engine.isOnCooldown(anchor))
			engine.emitTargeted(anchor, note, EchoLoomPlugin.getConfiguration().BASE_AMPLIFICATIONS.get(AnchorRole.CHIME_EMITTER));
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onBellRing(final BellRingEvent event) {
		final Block block = event.getBlock();
		final ResonanceNetwork network = EchoLoomPlugin.getResonanceNetwork();
		final Anchor anchor = network.getAnchorAt(new BlockKey(block.getLocation()));
		if (anchor == null)
			return;

		final PulseEngine engine = PulseEngine.getInstance();

		if (!engine.isOnCooldown(anchor))
			engine.emitBroadcast(anchor, anchor.getEmitFrequency(), EchoLoomPlugin.getConfiguration().BASE_AMPLIFICATIONS.get(AnchorRole.TOLL_EMITTER));
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onTargetHit(final TargetHitEvent event) {
		final Block block = event.getHitBlock();
		if (block == null)
			return;

		final ResonanceNetwork network = EchoLoomPlugin.getResonanceNetwork();
		final Anchor anchor = network.getAnchorAt(new BlockKey(block.getLocation()));
		if (anchor == null)
			return;

		final PulseEngine engine = PulseEngine.getInstance();

		if (!engine.isOnCooldown(anchor))
			engine.emitTargeted(anchor, anchor.getEmitFrequency(), event.getSignalStrength() * EchoLoomPlugin.getConfiguration().BASE_AMPLIFICATIONS.get(AnchorRole.BULLSEYE_EMITTER));
	}
}
