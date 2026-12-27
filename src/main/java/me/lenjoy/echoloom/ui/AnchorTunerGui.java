package me.lenjoy.echoloom.ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.TooltipDisplay;
import me.lenjoy.echoloom.EchoLoomPlugin;
import me.lenjoy.echoloom.model.Anchor;
import me.lenjoy.echoloom.model.HarmonicAspect;
import me.lenjoy.echoloom.network.ResonanceNetwork;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import lombok.Getter;

public final class AnchorTunerGui {

	@Getter
	private static final AnchorTunerGui instance = new AnchorTunerGui();

	private final Map<UUID, AnchorTunerHolder> anchorHolders = new HashMap<>();
	private Map<Integer, Button> buttons = new HashMap<>();

	private AnchorTunerGui() {
		buttons.put(2 * 9 + 4, new InformationButton());
		buttons.put(1 * 9 + 1, new MinFrequencyButton());
		buttons.put(1 * 9 + 2, new MaxFrequencyButton());
		buttons.put(1 * 9 + 4, new EmitFrequencyButton());
		buttons.put(1 * 9 + 7, new AspectButton());
	}

	public void open(final Player player, final Anchor anchor) {
		final AnchorTunerHolder holder = new AnchorTunerHolder(anchor.getPosition());
		final Inventory inv = Bukkit.createInventory(holder, 3 * 9, Component.text("Anchor Tuner"));

		holder.setInventory(inv);
		refresh(inv, anchor);
		anchorHolders.put(player.getUniqueId(), holder);

		player.openInventory(inv);
	}

	public void refresh(final Inventory inventory, final Anchor anchor) {
		for (final Map.Entry<Integer, Button> entry : buttons.entrySet()) {
			final Button button = entry.getValue();

			inventory.setItem(entry.getKey(), button.getItem(anchor));
		}
	}

	public void handleClick(final Player player, final int slot, final ClickType clickType) {
		if (!buttons.containsKey(slot) || !anchorHolders.containsKey(player.getUniqueId()))
			return;

		final AnchorTunerHolder holder = anchorHolders.get(player.getUniqueId());
		final Anchor anchor = EchoLoomPlugin.getResonanceNetwork().getAnchorAt(holder.getAnchorKey());
		if (anchor == null) {
			player.closeInventory();
			removeViewer(player);
			return;
		}

		final Button button = buttons.get(slot);
		button.onClick(player, clickType, anchor);

		refresh(holder.getInventory(), anchor);
	}

	public boolean isViewing(final Player player) {
		return anchorHolders.containsKey(player.getUniqueId());
	}

	public void removeViewer(final Player player) {
		if (!anchorHolders.containsKey(player.getUniqueId()))
			return;

		anchorHolders.remove(player.getUniqueId());
	}

	public void closeAllViewers() {
		anchorHolders.forEach((uuid, holder) -> holder.getInventory().close());
		anchorHolders.clear();
	}

	private static abstract class Button {

		public abstract void onClick(final Player player, ClickType clickType, final Anchor anchor);

		public abstract ItemStack getItem(final Anchor anchor);
	}

	private static final class InformationButton extends Button {

		@Override
		public void onClick(final Player player, final ClickType clickType, final Anchor anchor) {
		}

		@Override
		public ItemStack getItem(final Anchor anchor) {
			final ResonanceNetwork network = EchoLoomPlugin.getResonanceNetwork();
			final ItemStack item = ItemStack.of(Material.PAPER);
			final ItemMeta meta = item.getItemMeta();

			meta.displayName(Component.text("Anchor ", NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false)
					.append(Component.text("#" + anchor.getId(), NamedTextColor.YELLOW))
			);
			meta.lore(List.of(
					Component.text("- Role: ", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)
							.append(Component.text(anchor.getRole().name(), NamedTextColor.GREEN)),
					Component.text("- Position: ", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)
							.append(Component.text(anchor.getPosition().x() + ", " + anchor.getPosition().z(), NamedTextColor.WHITE)),
					Component.text("- Links: ", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)
							.append(Component.text(network.getLinkedAnchors(anchor).size(), NamedTextColor.YELLOW)),
					Component.text("- Cluster ID: ", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)
							.append(Component.text(network.getClusterId(anchor), NamedTextColor.AQUA)),
					Component.text("- Cluster size: ", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)
							.append(Component.text(network.getClusterAnchors(anchor).size(), NamedTextColor.LIGHT_PURPLE))
			));
			meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
			item.setItemMeta(meta);
			return item;
		}
	}

	private static final class MinFrequencyButton extends Button {

		@Override
		public void onClick(final Player player, final ClickType clickType, final Anchor anchor) {
			if (clickType.isLeftClick())
				anchor.getBand().shiftMin(1);
			else if (clickType.isRightClick())
				anchor.getBand().shiftMin(-1);

			player.playSound(player, Sound.UI_BUTTON_CLICK, 1, 2);
		}

		@Override
		public ItemStack getItem(final Anchor anchor) {
			final ItemStack item = ItemStack.of(Material.MUSIC_DISC_13);
			final ItemMeta meta = item.getItemMeta();

			meta.displayName(Component.text("Minimum Frequency: ", NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false)
					.append(Component.text(anchor.getBand().getMinFrequency(), NamedTextColor.YELLOW))
			);
			meta.lore(List.of(
					Component.text(""),
					Component.text("Left Click to increase by 1!", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
					Component.text("Right Click to decrease by 1!", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)
			));
			meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
			item.setItemMeta(meta);
			item.setData(DataComponentTypes.TOOLTIP_DISPLAY, TooltipDisplay.tooltipDisplay().addHiddenComponents(DataComponentTypes.JUKEBOX_PLAYABLE));
			return item;
		}
	}

	private static final class MaxFrequencyButton extends Button {

		@Override
		public void onClick(final Player player, final ClickType clickType, final Anchor anchor) {
			if (clickType.isLeftClick())
				anchor.getBand().shiftMax(1);
			else if (clickType.isRightClick())
				anchor.getBand().shiftMax(-1);

			player.playSound(player, Sound.UI_BUTTON_CLICK, 1, 2);
		}

		@Override
		public ItemStack getItem(final Anchor anchor) {
			final ItemStack item = ItemStack.of(Material.MUSIC_DISC_PIGSTEP);
			final ItemMeta meta = item.getItemMeta();

			meta.displayName(Component.text("Maximum Frequency: ", NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false)
					.append(Component.text(anchor.getBand().getMaxFrequency(), NamedTextColor.RED))
			);
			meta.lore(List.of(
					Component.text(""),
					Component.text("Left Click to increase by 1!", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
					Component.text("Right Click to decrease by 1!", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)
			));
			meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
			item.setItemMeta(meta);
			item.setData(DataComponentTypes.TOOLTIP_DISPLAY, TooltipDisplay.tooltipDisplay().addHiddenComponents(DataComponentTypes.JUKEBOX_PLAYABLE));
			return item;
		}
	}

	private static final class EmitFrequencyButton extends Button {

		@Override
		public void onClick(final Player player, final ClickType clickType, final Anchor anchor) {
			final int frequency = anchor.getEmitFrequency();

			if (clickType.isLeftClick())
				anchor.setEmitFrequency(Math.clamp(frequency + 1, 0, 24));
			else if (clickType.isRightClick())
				anchor.setEmitFrequency(Math.clamp(frequency - 1, 0, 24));

			player.playSound(player, Sound.UI_BUTTON_CLICK, 1, 2);
		}

		@Override
		public ItemStack getItem(final Anchor anchor) {
			final ItemStack item = ItemStack.of(Material.NOTE_BLOCK);
			final ItemMeta meta = item.getItemMeta();

			meta.displayName(Component.text("Emit Frequency: ", NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false)
					.append(Component.text(anchor.getEmitFrequency(), NamedTextColor.GREEN))
			);
			meta.lore(List.of(
					Component.text(""),
					Component.text("Left Click to increase by 1!", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
					Component.text("Right Click to decrease by 1!", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)
			));
			meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
			item.setItemMeta(meta);
			return item;
		}
	}

	private static final class AspectButton extends Button {

		@Override
		public void onClick(final Player player, final ClickType clickType, final Anchor anchor) {
			final HarmonicAspect next = anchor.getAspect().next();
			anchor.setAspect(next);

			player.playSound(player, Sound.UI_BUTTON_CLICK, 1, 2);
		}

		@Override
		public ItemStack getItem(final Anchor anchor) {
			final HarmonicAspect aspect = anchor.getAspect();
			final HarmonicAspect next = aspect.next();

			final ItemStack item = ItemStack.of(aspect.getMaterial());
			final ItemMeta meta = item.getItemMeta();
			final List<Component> lore = new ArrayList<>();

			for (final HarmonicAspect other : HarmonicAspect.values()) {
				final boolean isCurrent = aspect == other;
				lore.add(Component.text((isCurrent ? " " : "") + "> " + other, isCurrent ? NamedTextColor.DARK_AQUA : NamedTextColor.DARK_GRAY)
						.decoration(TextDecoration.ITALIC, false));
			}
			lore.add(Component.text("Click to cycle to ", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)
					.append(Component.text(next.name(), NamedTextColor.YELLOW))
					.append(Component.text("!", NamedTextColor.GRAY))
			);

			meta.displayName(Component.text("Harmonic Aspect", NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false));
			meta.lore(lore);

			item.setItemMeta(meta);
			meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
			item.setData(DataComponentTypes.TOOLTIP_DISPLAY, TooltipDisplay.tooltipDisplay().addHiddenComponents(DataComponentTypes.ATTRIBUTE_MODIFIERS));
			return item;
		}
	}
}
