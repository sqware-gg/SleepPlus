package dev.sleepplus.listener;

import dev.sleepplus.sleep.SleepService;
import dev.sleepplus.sleep.SleepService.UpdateReason;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerBedEnterEvent;
import org.bukkit.event.player.PlayerBedLeaveEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.weather.ThunderChangeEvent;
import org.bukkit.event.weather.WeatherChangeEvent;
import org.bukkit.event.world.WorldLoadEvent;

public final class SleepListener implements Listener {
    private final SleepService sleepService;

    public SleepListener(SleepService sleepService) {
        this.sleepService = sleepService;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onBedEnterAllowance(PlayerBedEnterEvent event) {
        if (event.getBedEnterResult() == PlayerBedEnterEvent.BedEnterResult.NOT_POSSIBLE_NOW
                && sleepService.shouldAllowRainBedEntry(event.getPlayer())) {
            event.setUseBed(Event.Result.ALLOW);
            event.setCancelled(false);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBedEnter(PlayerBedEnterEvent event) {
        if (event.getBedEnterResult() == PlayerBedEnterEvent.BedEnterResult.OK || event.useBed() == Event.Result.ALLOW) {
            sleepService.scheduleUpdate(event.getPlayer().getWorld(), UpdateReason.BED_ENTER, event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBedLeave(PlayerBedLeaveEvent event) {
        sleepService.scheduleUpdate(event.getPlayer().getWorld(), UpdateReason.BED_LEAVE, event.getPlayer());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        sleepService.scheduleUpdate(event.getPlayer().getWorld(), UpdateReason.PLAYER_CHANGE, event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        sleepService.scheduleUpdate(event.getPlayer().getWorld(), UpdateReason.PLAYER_CHANGE, event.getPlayer());
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        sleepService.scheduleUpdate(event.getFrom(), UpdateReason.WORLD_CHANGE, event.getPlayer());
        sleepService.scheduleUpdate(event.getPlayer().getWorld(), UpdateReason.WORLD_CHANGE, event.getPlayer());
    }

    @EventHandler
    public void onGameModeChange(PlayerGameModeChangeEvent event) {
        sleepService.scheduleUpdate(event.getPlayer().getWorld(), UpdateReason.PLAYER_CHANGE, event.getPlayer());
    }

    @EventHandler
    public void onWeatherChange(WeatherChangeEvent event) {
        sleepService.scheduleUpdate(event.getWorld(), UpdateReason.WEATHER_CHANGE, null);
    }

    @EventHandler
    public void onThunderChange(ThunderChangeEvent event) {
        sleepService.scheduleUpdate(event.getWorld(), UpdateReason.WEATHER_CHANGE, null);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        sleepService.applyGamerule(event.getWorld());
        sleepService.scheduleUpdate(event.getWorld(), UpdateReason.WORLD_CHANGE, null);
    }
}
