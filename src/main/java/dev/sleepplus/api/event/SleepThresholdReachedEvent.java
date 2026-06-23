package dev.sleepplus.api.event;

import java.util.Set;
import java.util.UUID;
import org.bukkit.World;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

public final class SleepThresholdReachedEvent extends Event implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();

    private final World world;
    private final int sleeping;
    private final int required;
    private final int eligible;
    private final int percentage;
    private final Set<UUID> sleepers;
    private boolean cancelled;

    public SleepThresholdReachedEvent(World world, int sleeping, int required, int eligible, int percentage, Set<UUID> sleepers) {
        this.world = world;
        this.sleeping = sleeping;
        this.required = required;
        this.eligible = eligible;
        this.percentage = percentage;
        this.sleepers = Set.copyOf(sleepers);
    }

    public World world() {
        return world;
    }

    public int sleeping() {
        return sleeping;
    }

    public int required() {
        return required;
    }

    public int eligible() {
        return eligible;
    }

    public int percentage() {
        return percentage;
    }

    public Set<UUID> sleepers() {
        return sleepers;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancelled) {
        this.cancelled = cancelled;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
