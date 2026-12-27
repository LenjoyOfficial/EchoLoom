package me.lenjoy.echoloom.ui;

import java.util.List;

import me.lenjoy.echoloom.EchoLoomPlugin;
import me.lenjoy.echoloom.model.Anchor;
import me.lenjoy.echoloom.network.ResonanceNetwork;
import me.lenjoy.echoloom.storage.EchoLoomConfig;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Note;

public final class MessageFormatter {

	public static String formatNoteName(final int frequency) {
		final Note note = new Note(frequency);
		return note.getTone().name() + (note.isSharped() ? "#" : "") + note.getOctave();
	}

	public static Component formatAnchorInfo(final Anchor anchor, final int clusterId) {
		final ResonanceNetwork network = EchoLoomPlugin.getResonanceNetwork();
		final int clusterSize = network.getClusterAnchors(anchor).size();
		final int linkCount = network.getLinkedAnchors(anchor).size();

		return Component.text("Anchor ", NamedTextColor.AQUA).append(Component.text("#" + anchor.getId(), NamedTextColor.YELLOW))
				.append(Component.text("  Role: ", NamedTextColor.GRAY).append(Component.text(anchor.getRole().name(), NamedTextColor.YELLOW)))
				.append(Component.text("  Frequency band: ", NamedTextColor.GRAY)
						.append(Component.text("[" + anchor.getBand().getMinFrequency() + "-" + anchor.getBand().getMaxFrequency() + "]", NamedTextColor.AQUA)))
				.append(Component.text("  Cluster size: ", NamedTextColor.GRAY).append(Component.text(clusterSize, NamedTextColor.YELLOW)))
				.append(Component.text("  Links: ", NamedTextColor.GRAY).append(Component.text(linkCount, NamedTextColor.YELLOW)));
	}

	public static Component formatClusterSummary(final int clusterId, final double stability, final List<Anchor> nodes) {
		final ResonanceNetwork network = EchoLoomPlugin.getResonanceNetwork();
		final EchoLoomConfig config = EchoLoomPlugin.getConfiguration();

		return Component.text("Cluster ", NamedTextColor.DARK_AQUA).append(Component.text("#" + clusterId, NamedTextColor.YELLOW))
				.append(Component.text("  Size: ", NamedTextColor.GRAY).append(Component.text(nodes.size(), NamedTextColor.AQUA)))
				.append(Component.text("  Stability: ", NamedTextColor.GRAY).append(Component.text(stability + "/" + config.CLUSTER_MAX_STABILITY, NamedTextColor.LIGHT_PURPLE)));
	}
}
