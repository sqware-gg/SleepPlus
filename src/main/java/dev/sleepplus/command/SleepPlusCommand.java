package dev.sleepplus.command;

import dev.sleepplus.SleepPlusPlugin;
import dev.sleepplus.config.SleepPlusConfig.SkipMode;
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

public final class SleepPlusCommand implements CommandExecutor, TabCompleter {
    private final SleepPlusPlugin plugin;
    private final SleepService sleepService;

    public SleepPlusCommand(SleepPlusPlugin plugin, SleepService sleepService) {
        this.plugin = plugin;
        this.sleepService = sleepService;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("sleepplus.admin")) {
            message(sender, "no-permission", Map.of());
            return true;
        }

        if (args.length == 0 || "status".equalsIgnoreCase(args[0])) {
            World world = resolveWorld(sender, args, 1);
            if (world == null) {
                message(sender, "unknown-world", Map.of());
                return true;
            }
            sleepService.sendStatus(sender, world);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "reload" -> {
                plugin.reloadPlugin();
                message(sender, "reloaded", Map.of());
            }
            case "skip" -> skip(sender, args);
            case "cancel" -> cancel(sender, args);
            case "set" -> setPercentage(sender, args);
            case "gamerule" -> {
                sleepService.applyGamerules();
                message(sender, "gamerule-applied", Map.of());
            }
            case "list" -> {
                World world = resolveWorld(sender, args, 1);
                if (world == null) {
                    message(sender, "unknown-world", Map.of());
                    return true;
                }
                sleepService.sendList(sender, world);
            }
            default -> message(sender, "usage-admin", Map.of());
        }
        return true;
    }

    private void cancel(CommandSender sender, String[] args) {
        World world = resolveWorld(sender, args, 1);
        if (world == null) {
            message(sender, "unknown-world", Map.of());
            return;
        }
        if (sleepService.cancelSkip(world, true)) {
            if (!receivesBroadcast(sender, world)) {
                message(sender, "skip-cancelled", Map.of("world", world.getName()));
            }
        } else {
            message(sender, "skip-not-running", Map.of("world", world.getName()));
        }
    }

    private void skip(CommandSender sender, String[] args) {
        World world = resolveWorld(sender, args, 1);
        int modeIndex = 2;
        if (args.length >= 2 && isMode(args[1])) {
            world = resolveWorld(sender, new String[0], 0);
            modeIndex = 1;
        }
        if (world == null) {
            message(sender, "unknown-world", Map.of());
            return;
        }

        SkipMode mode = args.length > modeIndex && isMode(args[modeIndex])
                ? SkipMode.valueOf(args[modeIndex].toUpperCase(Locale.ROOT))
                : sleepService.config().skipMode();
        if (sleepService.forceSkip(world, mode)) {
            message(sender, "force-skipped", Map.of("world", world.getName()));
        } else {
            message(sender, "skip-not-needed", Map.of("world", world.getName()));
        }
    }

    private void setPercentage(CommandSender sender, String[] args) {
        if (args.length < 2 || !isInteger(args[1])) {
            sender.sendMessage(Text.color(sleepService.config().prefix()
                    + "&7Usage: &#2b98fd/sleepplus set <1-100> [world]"));
            return;
        }
        int percentage = Integer.parseInt(args[1]);
        if (percentage < 1 || percentage > 100) {
            message(sender, "invalid-percentage", Map.of());
            return;
        }
        if (args.length >= 3) {
            World world = Bukkit.getWorld(args[2]);
            if (world == null) {
                message(sender, "unknown-world", Map.of());
                return;
            }
            plugin.getConfig().set("worlds.overrides." + world.getName() + ".enabled", true);
            plugin.getConfig().set("worlds.overrides." + world.getName() + ".percentage", percentage);
            plugin.saveConfig();
            plugin.reloadPlugin();
            message(sender, "percent-set", Map.of("scope", world.getName(), "percentage", Integer.toString(percentage)));
            return;
        }

        plugin.getConfig().set("sleep.percentage", percentage);
        plugin.saveConfig();
        plugin.reloadPlugin();
        message(sender, "percent-set", Map.of("scope", "global", "percentage", Integer.toString(percentage)));
    }

    private boolean isMode(String value) {
        return "instant".equalsIgnoreCase(value) || "smooth".equalsIgnoreCase(value);
    }

    private boolean isInteger(String value) {
        try {
            Integer.parseInt(value);
            return true;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    private boolean receivesBroadcast(CommandSender sender, World world) {
        if (sender instanceof Player player) {
            return player.getWorld().equals(world) && player.hasPermission("sleepplus.notify");
        }
        return sleepService.config().broadcastConsole();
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
        if (!sender.hasPermission("sleepplus.admin")) {
            return List.of();
        }
        if (args.length == 1) {
            return filter(List.of("status", "reload", "skip", "cancel", "set", "gamerule", "list"), args[0]);
        }
        if (args.length == 2 && List.of("status", "skip", "cancel", "list").contains(args[0].toLowerCase(Locale.ROOT))) {
            List<String> options = new ArrayList<>(worldNames());
            if ("skip".equalsIgnoreCase(args[0])) {
                options.add("instant");
                options.add("smooth");
            }
            return filter(options, args[1]);
        }
        if (args.length == 2 && "set".equalsIgnoreCase(args[0])) {
            return filter(List.of("25", "35", "50", "75", "100"), args[1]);
        }
        if (args.length == 3 && "skip".equalsIgnoreCase(args[0])) {
            return filter(List.of("instant", "smooth"), args[2]);
        }
        if (args.length == 3 && "set".equalsIgnoreCase(args[0])) {
            return filter(worldNames(), args[2]);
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
