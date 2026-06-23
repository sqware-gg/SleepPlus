package dev.sleepplus.command;

import dev.sleepplus.sleep.SleepService;
import dev.sleepplus.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class SleepCommand implements CommandExecutor, TabCompleter {
    private final SleepService sleepService;

    public SleepCommand(SleepService sleepService) {
        this.sleepService = sleepService;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || "status".equalsIgnoreCase(args[0])) {
            if (!sender.hasPermission("sleepplus.status")) {
                message(sender, "no-permission", Map.of());
                return true;
            }
            World world = resolveWorld(sender, args, 1);
            if (world == null) {
                message(sender, "unknown-world", Map.of());
                return true;
            }
            sleepService.sendStatus(sender, world);
            return true;
        }

        if ("list".equalsIgnoreCase(args[0])) {
            if (!sender.hasPermission("sleepplus.list")) {
                message(sender, "no-permission", Map.of());
                return true;
            }
            World world = resolveWorld(sender, args, 1);
            if (world == null) {
                message(sender, "unknown-world", Map.of());
                return true;
            }
            sleepService.sendList(sender, world);
            return true;
        }

        if ("ignore".equalsIgnoreCase(args[0])) {
            if (!(sender instanceof Player player)) {
                message(sender, "players-only", Map.of());
                return true;
            }
            if (!player.hasPermission("sleepplus.ignore")) {
                message(sender, "no-permission", Map.of());
                return true;
            }

            boolean ignored = parseToggle(args, !sleepService.isIgnoring(player));
            sleepService.setIgnoring(player, ignored);
            message(player, ignored ? "ignore-on" : "ignore-off", Map.of());
            return true;
        }

        message(sender, "usage-player", Map.of());
        return true;
    }

    private boolean parseToggle(String[] args, boolean fallback) {
        if (args.length < 2) {
            return fallback;
        }
        String value = args[1].toLowerCase(Locale.ROOT);
        if (List.of("on", "true", "yes", "enable", "enabled").contains(value)) {
            return true;
        }
        if (List.of("off", "false", "no", "disable", "disabled").contains(value)) {
            return false;
        }
        return fallback;
    }

    private World resolveWorld(CommandSender sender, String[] args, int index) {
        if (args.length > index) {
            return Bukkit.getWorld(args[index]);
        }
        if (sender instanceof Player player) {
            return player.getWorld();
        }
        return Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0);
    }

    private void message(CommandSender sender, String key, Map<String, String> placeholders) {
        sender.sendMessage(Text.color(sleepService.config().prefix()
                + Text.render(sleepService.config().message(key), placeholders)));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return filter(List.of("status", "list", "ignore"), args[0]);
        }
        if (args.length == 2 && List.of("status", "list").contains(args[0].toLowerCase(Locale.ROOT))) {
            return filter(worldNames(), args[1]);
        }
        if (args.length == 2 && "ignore".equalsIgnoreCase(args[0])) {
            return filter(List.of("on", "off"), args[1]);
        }
        return List.of();
    }

    private List<String> worldNames() {
        List<String> names = new ArrayList<>();
        for (World world : Bukkit.getWorlds()) {
            names.add(world.getName());
        }
        return names;
    }

    private List<String> filter(List<String> values, String prefix) {
        String normalized = prefix.toLowerCase(Locale.ROOT);
        return values.stream()
                .filter(value -> value.toLowerCase(Locale.ROOT).startsWith(normalized))
                .toList();
    }
}
