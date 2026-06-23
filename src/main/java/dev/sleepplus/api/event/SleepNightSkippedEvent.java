package dev.sleepplus.api.event;

import java.util.Set;
import java.util.UUID;
import org.bukkit.World;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

public final class SleepNightSkippedEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();

    private final World world;
    private final long timeBefore;
    private final long timeAfter;
    private final boolean timeAdvanced;
    private final boolean weatherCleared;
    private final Set<UUID> sleepers;

    public SleepNightSkippedEvent(
            World world,
            long timeBefore,
            long timeAfter,
            boolean timeAdvanced,
            boolean weatherCleared,
            Set<UUID> sleepers
    ) {
        this.world = world;
        this.timeBefore = timeBefore;
        this.timeAfter = timeAfter;
        this.timeAdvanced = timeAdvanced;
        this.weatherCleared = weatherCleared;
        this.sleepers = Set.copyOf(sleepers);
    }

    public World world() {
        return world;
    }

    public long timeBefore() {
        return timeBefore;
    }

    public long timeAfter() {
        return timeAfter;
    }

    public boolean timeAdvanced() {
        return timeAdvanced;
    }

    public boolean weatherCleared() {
        return weatherCleared;
    }

    public Set<UUID> sleepers() {
        return sleepers;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
