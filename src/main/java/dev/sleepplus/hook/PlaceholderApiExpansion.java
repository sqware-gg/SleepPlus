package dev.sleepplus.hook;

import dev.sleepplus.sleep.SleepService;
import dev.sleepplus.sleep.SleepStatus;
import java.util.List;
import java.util.Locale;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class PlaceholderApiExpansion extends PlaceholderExpansion {
    private final JavaPlugin plugin;
    private final SleepService sleepService;

    public PlaceholderApiExpansion(JavaPlugin plugin, SleepService sleepService) {
        this.plugin = plugin;
        this.sleepService = sleepService;
    }

    @Override
    public String getAuthor() {
        return "SQWARE / Conflict";
    }

    @Override
    public String getIdentifier() {
        return "sleepplus";
    }

    @Override
    public String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, String params) {
        if (params == null) {
            return "";
        }
        Player online = player == null ? null : player.getPlayer();
        World world = online == null ? firstWorld() : online.getWorld();
        SleepStatus status = sleepService.status(world);
        String key = params.toLowerCase(Locale.ROOT);

        return switch (key) {
            case "world" -> status.worldName();
            case "sleeping" -> Integer.toString(status.sleeping());
            case "required" -> Integer.toString(status.required());
            case "eligible" -> Integer.toString(status.eligible());
            case "percentage" -> Integer.toString(status.percentage());
            case "progress" -> Integer.toString(status.progressPercent());
            case "active" -> Boolean.toString(status.active());
            case "threshold_met" -> Boolean.toString(status.thresholdMet());
            case "night" -> Boolean.toString(status.night());
            case "weather_sleep" -> Boolean.toString(status.weatherSleep());
            case "ignored" -> player == null ? "false" : Boolean.toString(sleepService.isIgnoring(player.getUniqueId()));
            default -> null;
        };
    }

    private World firstWorld() {
        List<World> worlds = plugin.getServer().getWorlds();
        return worlds.isEmpty() ? null : worlds.get(0);
    }
}
