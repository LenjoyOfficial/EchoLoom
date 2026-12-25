package me.lenjoy.echoloom.simulation;

import java.util.logging.Logger;

import me.lenjoy.echoloom.EchoLoomPlugin;
import me.lenjoy.echoloom.model.Anchor;
import me.lenjoy.echoloom.model.AnchorRole;
import me.lenjoy.echoloom.model.ScheduledPulse;
import me.lenjoy.echoloom.storage.EchoLoomConfig;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public final class ReceiverEffectExecutor {

	private static final Logger LOGGER = EchoLoomPlugin.getInstance().getLogger();

	public static void execute(final Anchor anchor, final ScheduledPulse pulse) {
		if (anchor.getRole() != AnchorRole.RECEIVER)
			throw new IllegalArgumentException("Only receivers can execute a harmonic aspect");
		if (!anchor.getBand().accepts(pulse.frequency()))
			return;

		switch (anchor.getAspect()) {
			case KINETIC -> applyKinetic(anchor.getBukkitLocation().add(0.5, 0.5, 0.5), anchor, pulse);
			case MENDING -> applyMending(anchor.getBukkitLocation().add(0.5, 0.5, 0.5), pulse);
			case WARDING -> applyWarding(anchor.getBukkitLocation().add(0.5, 0.5, 0.5), pulse);
			case BEACON -> applyBeacon(anchor.getBukkitLocation().add(0.5, 0.5, 0.5), anchor, pulse);
		}

		LOGGER.info("Executed harmonic aspect " + anchor.getAspect() + " for receiver at " + anchor.getPosition());
	}

	public static void applyKinetic(final Location location, final Anchor anchor, final ScheduledPulse pulse) {
		final EchoLoomConfig config = EchoLoomPlugin.getConfiguration();
		final World world = location.getWorld();
		final double radius = pulse.overdrive() ? config.RECEIVER_RADIUS_OVERDRIVE : config.RECEIVER_RADIUS_STANDARD;

		for (final Entity entity : world.getNearbyEntitiesByType(Entity.class, location, radius)) {
			if (!(entity instanceof LivingEntity) && !(entity instanceof Item))
				continue;

			entity.setVelocity(anchor.getLaunchDirection().clone().multiply(pulse.overdrive() ? config.KINETIC_MAX_VELOCITY : config.KINETIC_BASE_VELOCITY));
			if (pulse.overdrive())
				world.spawnParticle(Particle.SONIC_BOOM, entity.getLocation(), 1);
		}

		world.playSound(location, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1, 0.5f);
	}

	public static void applyMending(final Location location, final ScheduledPulse pulse) {
		final EchoLoomConfig config = EchoLoomPlugin.getConfiguration();
		final World world = location.getWorld();
		final double radius = pulse.overdrive() ? config.RECEIVER_RADIUS_OVERDRIVE : config.RECEIVER_RADIUS_STANDARD;

		world.playSound(location, Sound.ENTITY_VILLAGER_YES, 1, 1);
		for (final LivingEntity entity : world.getNearbyEntitiesByType(LivingEntity.class, location, radius)) {
			if (entity instanceof Monster)
				continue;

			entity.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, pulse.overdrive() ? config.MENDING_REGEN_OVERDRIVE_TICKS : config.MENDING_REGEN_STANDARD_TICKS, 2));
		}

		for (int dx = (int) -radius; dx <= radius; dx++) {
			for (int dy = (int) -radius; dy <= radius; dy++) {
				for (int dz = (int) -radius; dz <= radius; dz++) {
					if (!world.isChunkLoaded((location.getBlockX() + dx) >> 4, (location.getBlockZ() + dz) >> 4))
						continue;

					final Block block = world.getBlockAt(location.getBlockX() + dx, location.getBlockY() + dy, location.getBlockZ() + dz);
					final BlockData blockData = block.getBlockData();
					if (!Tag.CROPS.isTagged(block.getType()) || !(blockData instanceof final Ageable cropBlock))
						continue;

					cropBlock.setAge(Math.min(cropBlock.getMaximumAge(), cropBlock.getAge() + (pulse.overdrive() ? config.MENDING_CROP_STAGES_OVERDRIVE : config.MENDING_CROP_STAGES_STANDARD)));
					block.setBlockData(cropBlock);
				}
			}
		}
	}

	public static void applyWarding(final Location location, final ScheduledPulse pulse) {
		final EchoLoomConfig config = EchoLoomPlugin.getConfiguration();
		final World world = location.getWorld();
		final double radius = pulse.overdrive() ? config.RECEIVER_RADIUS_OVERDRIVE : config.RECEIVER_RADIUS_STANDARD;

		for (final Monster monster : world.getNearbyEntitiesByType(Monster.class, location, radius)) {
			if (monster.isDead() || monster.isMarkedInvulnerable())
				continue;

			monster.damage(pulse.overdrive() ? config.WARDING_DAMAGE_OVERDRIVE : config.WARDING_DAMAGE_STANDARD, DamageSource.builder(DamageType.GENERIC).withDamageLocation(location).build());
			monster.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, config.WARDING_DEBUFF_TICKS, 2));
			monster.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, config.WARDING_DEBUFF_TICKS, 1));
		}
	}

	public static void applyBeacon(final Location location, final Anchor anchor, final ScheduledPulse pulse) {
		final EchoLoomConfig config = EchoLoomPlugin.getConfiguration();
		final World world = location.getWorld();
		final double radius = pulse.overdrive() ? config.RECEIVER_RADIUS_OVERDRIVE : config.RECEIVER_RADIUS_STANDARD;

		for (int i = 0; i < 3; i++) {
			world.playSound(location, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1, 1);
		}

		final TextComponent text = Component.text("Pulse frequency: ")
				.append(Component.text(pulse.frequency() + "Hz", NamedTextColor.AQUA))
				.append(Component.text(" with amplitude: "))
				.append(Component.text(pulse.amplitude(), NamedTextColor.YELLOW))
				.append(Component.text(" and hop count: "))
				.append(Component.text(pulse.hopCount(), NamedTextColor.RED));
		for (final Player player : world.getNearbyPlayers(location, radius)) {
			player.sendMessage(text);
		}
	}
}
