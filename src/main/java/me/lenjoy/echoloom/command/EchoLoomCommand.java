package me.lenjoy.echoloom.command;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import me.lenjoy.echoloom.EchoLoomPlugin;
import me.lenjoy.echoloom.structure.BinaryMinHeap;
import me.lenjoy.echoloom.structure.RingBuffer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class EchoLoomCommand implements CommandExecutor, TabCompleter {
	@Override
	public boolean onCommand(@NotNull final CommandSender sender, @NotNull final Command command, @NotNull final String label, final @NotNull String @NotNull [] args) {
		if (!(sender instanceof final Player player))
			return false;

		final EchoLoomPlugin plugin = EchoLoomPlugin.getInstance();

		switch (args[0].toLowerCase(Locale.ROOT)) {
			case "heap":
				final BinaryMinHeap<Integer> heap = new BinaryMinHeap<>(Comparator.comparingInt(Integer::intValue));
				for (final int i : Arrays.asList(5, 3, 8, 1, 4)) {
					heap.push(i);
					player.sendMessage("Pushed: " + i);
					player.sendMessage(heap.toString());
				}
				final int pop = heap.pop();
				player.sendMessage("Popped: " + pop);
				player.sendMessage(heap.toString());

				break;

			case "ring":
				final RingBuffer<Integer> ring = new RingBuffer<>(5);
				for (final int i : Arrays.asList(1, 2, 3, 4, 5, 6)) {
					ring.add(i);
					player.sendMessage("Added: " + i);
				}
				player.sendMessage("Ring buffer: " + ring);
		}

		return true;
	}

	@Override
	public @Nullable List<String> onTabComplete(@NotNull final CommandSender sender, @NotNull final Command command, @NotNull final String label, final @NotNull String @NotNull [] args) {
		final List<String> list = Arrays.asList("heap", "ring", "graph", "disjoint", "grid");
		if (args.length == 1) {
			final List<String> completions = new ArrayList<>();
			for (final String s : list) {
				if (s.startsWith(args[0]))
					completions.add(s);
			}

			return completions;
		}

		return Collections.emptyList();
	}
}
