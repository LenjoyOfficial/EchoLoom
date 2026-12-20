package me.lenjoy.echoloom.network;

import java.util.logging.Logger;

import me.lenjoy.echoloom.EchoLoomPlugin;
import me.lenjoy.echoloom.storage.EchoLoomConfig;
import me.lenjoy.echoloom.structure.BlockKey;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.util.BlockIterator;
import org.bukkit.util.Vector;

public final class AcousticRaycaster {

	private static final Logger LOGGER = EchoLoomPlugin.getInstance().getLogger();

	public static AcousticLinkResult evaluateLink(final World world, final BlockKey source, final BlockKey target) {
		final Location sourceLoc = new Location(world, source.x(), source.y(), source.z()).add(0.5, 0.5, 0.5);
		final Location targetLoc = new Location(world, target.x(), target.y(), target.z()).add(0.5, 0.5, 0.5);
		final Vector direction = targetLoc.toVector().subtract(sourceLoc.toVector()).normalize();
		final double dist = sourceLoc.distance(targetLoc);

		final EchoLoomConfig config = EchoLoomPlugin.getConfiguration();
		final ResonanceNetwork network = EchoLoomPlugin.getResonanceNetwork();
		if (dist > config.MAX_LINK_RADIUS || dist == 0)
			return new AcousticLinkResult(false, 0.0, 0);

		final BlockIterator iter = new BlockIterator(world, sourceLoc.toVector(), direction, 0, config.MAX_LINK_RADIUS);
		double weight = dist;

		while (iter.hasNext()) {
			final Block block = iter.next();
			final Location location = block.getLocation();
			final BlockKey blockKey = new BlockKey(location);
			if (source.distanceSquared(blockKey) < 1.0)
				continue;
			if (target.distanceSquared(blockKey) < 1.0)
				break;

			if (!world.isChunkLoaded(location.getChunk()) || Tag.WOOL.isTagged(block.getType()) || Tag.WOOL_CARPETS.isTagged(block.getType()))
				return new AcousticLinkResult(false, 0.0, 0);

			if (block.getType().isAir() || block.isPassable())
				continue;

			if (!block.getType().isOccluding()) {
				weight += config.GLASS_ATTENUATION_PER_BLOCK;
				LOGGER.info("Transparent block detected at " + blockKey + ", new weight: " + weight);

			} else if (block.getType() == Material.AMETHYST_BLOCK && network.getAnchorAt(new BlockKey(block.getLocation())) == null) {
				weight += config.AMETHYST_AMPLIFICATION_PER_BLOCK;
				LOGGER.info("Amethyst block detected at " + blockKey + ", new weight: " + weight);

			} else if (block.getType().isSolid()) {
				weight += config.SOLID_ATTENUATION_PER_BLOCK;
				LOGGER.info("Solid block detected at " + blockKey + ", new weight: " + weight);
			}
		}

		if (weight > config.MAX_ATTENUATION_COST)
			return new AcousticLinkResult(false, 0.0, 0);

		return new AcousticLinkResult(true, weight, (int) Math.round(dist / config.PULSE_TRAVEL_SPEED));
	}
}
