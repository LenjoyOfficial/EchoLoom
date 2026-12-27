package me.lenjoy.echoloom;

import java.util.Arrays;

import io.papermc.paper.persistence.PersistentDataKey;
import me.lenjoy.echoloom.command.EchoLoomCommand;
import me.lenjoy.echoloom.listener.EmitterStimulusListener;
import me.lenjoy.echoloom.listener.TunerGuiListener;
import me.lenjoy.echoloom.listener.TuningForkListener;
import me.lenjoy.echoloom.listener.WorldOcclusionListener;
import me.lenjoy.echoloom.network.ResonanceNetwork;
import me.lenjoy.echoloom.simulation.PulseEngine;
import me.lenjoy.echoloom.simulation.PulseScheduler;
import me.lenjoy.echoloom.storage.EchoLoomConfig;
import me.lenjoy.echoloom.ui.AnchorTunerGui;
import me.lenjoy.echoloom.ui.ClusterHudManager;
import me.lenjoy.echoloom.ui.LinkVisualizer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class EchoLoomPlugin extends JavaPlugin {

	public static final String NAMESPACE = "echoloom";

	public static final NamespacedKey TUNING_FORK_RECIPE = new NamespacedKey(NAMESPACE, "tuning_fork_recipe");
	public static final PersistentDataKey<Byte> TUNING_FORK_KEY = PersistentDataKey.of(new NamespacedKey(NAMESPACE, "tuning_fork"), PersistentDataType.BYTE);

	private EchoLoomConfig config;
	private ResonanceNetwork resonanceNetwork;

	@Override
	public void onEnable() {
		this.config = new EchoLoomConfig();
		this.config.load();

		this.resonanceNetwork = new ResonanceNetwork();

		final ShapedRecipe recipe = new ShapedRecipe(TUNING_FORK_RECIPE, createTuningForkItem());
		recipe.shape("A A", "BAB", " C ");
		recipe.setIngredient('A', Material.AMETHYST_SHARD);
		recipe.setIngredient('B', Material.COPPER_INGOT);
		recipe.setIngredient('C', Material.IRON_INGOT);

		Bukkit.addRecipe(recipe);

		final EchoLoomCommand executor = new EchoLoomCommand();
		Bukkit.getPluginCommand("echoloom").setExecutor(executor);
		Bukkit.getPluginCommand("echoloom").setTabCompleter(executor);

		Bukkit.getPluginManager().registerEvents(new TuningForkListener(), this);
		Bukkit.getPluginManager().registerEvents(new WorldOcclusionListener(), this);
		Bukkit.getPluginManager().registerEvents(new EmitterStimulusListener(), this);
		Bukkit.getPluginManager().registerEvents(new TunerGuiListener(), this);

		LinkVisualizer.getInstance().start();
		PulseScheduler.getInstance().start();
		ClusterHudManager.getInstance().start();
	}

	public ItemStack createTuningForkItem() {
		final ItemStack item = ItemStack.of(Material.AMETHYST_SHARD);
		final ItemMeta meta = item.getItemMeta();

		meta.setMaxStackSize(1);
		meta.setEnchantmentGlintOverride(true);
		meta.displayName(Component.text("Harmonic Tuning Fork", NamedTextColor.AQUA, TextDecoration.BOLD).decoration(TextDecoration.ITALIC, false));

		final var lore = Arrays.asList(
				Component.text("Resonates with living acoustic networks.", NamedTextColor.GRAY)
						.decoration(TextDecoration.ITALIC, false),
				Component.text("Sneak + Right-Click ", NamedTextColor.AQUA)
						.append(Component.text("block to attune / unattune", NamedTextColor.GRAY))
						.decoration(TextDecoration.ITALIC, false),
				Component.text("Right-Click ", NamedTextColor.AQUA)
						.append(Component.text("Anchor to tune • ", NamedTextColor.GRAY))
						.append(Component.text("Left-Click", NamedTextColor.AQUA))
						.append(Component.text(" air to toggle beams", NamedTextColor.GRAY))
						.decoration(TextDecoration.ITALIC, false)
		);
		meta.lore(lore);
		meta.getPersistentDataContainer().set(TUNING_FORK_KEY, (byte) 1);

		item.setItemMeta(meta);
		return item;
	}

	public boolean isTuningFork(final ItemStack item) {
		return item != null && item.hasItemMeta() && item.getItemMeta().getPersistentDataContainer().has(TUNING_FORK_KEY);
	}

	@Override
	public void onDisable() {
		Bukkit.removeRecipe(TUNING_FORK_RECIPE);

		LinkVisualizer.getInstance().stop();
		PulseScheduler.getInstance().stop();
		ClusterHudManager.getInstance().stop();
		PulseEngine.getInstance().stopAllCooldowns();
		AnchorTunerGui.getInstance().closeAllViewers();
	}

	public static EchoLoomPlugin getInstance() {
		return JavaPlugin.getPlugin(EchoLoomPlugin.class);
	}

	public static EchoLoomConfig getConfiguration() {
		return getInstance().config;
	}

	public static ResonanceNetwork getResonanceNetwork() {
		return getInstance().resonanceNetwork;
	}
}
