package dev.sleepplus.sleep;

import dev.sleepplus.api.event.SleepNightSkippedEvent;
import dev.sleepplus.api.event.SleepThresholdReachedEvent;
import dev.sleepplus.config.SleepPlusConfig;
import dev.sleepplus.config.SleepPlusConfig.PhantomResetMode;
import dev.sleepplus.config.SleepPlusConfig.SkipMode;
import dev.sleepplus.config.SleepPlusConfig.SoundSettings;
import dev.sleepplus.config.SleepPlusConfig.WorldSleepSettings;
import dev.sleepplus.util.Text;
import dev.sleepplus.util.TimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.GameRules;
import org.bukkit.Statistic;
import org.bukkit.World;
import org.bukkit.boss.BossBar;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.metadata.MetadataValue;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

public final class SleepService {
    private final JavaPlugin plugin;
    private final PlayerPreferenceStore preferences;
    private final Map<String, BossBar> bossBars = new HashMap<>();
    private final Map<String, Integer> originalGamerules = new HashMap<>();
    private final Set<String> managedGameruleWorlds = new HashSet<>();
    private final Map<String, Long> cooldownUntilMillis = new HashMap<>();
    private final Map<String, Long> lastProgressChatMillis = new HashMap<>();
    private final Map<String, BukkitTask> smoothTasks = new HashMap<>();
    private final Map<String, PendingUpdate> pendingUpdates = new HashMap<>();
    private final Set<String> scheduledUpdateWorlds = new HashSet<>();
    private SleepPlusConfig config;
    private BukkitTask updateTask;

    public SleepService(JavaPlugin plugin, SleepPlusConfig config, PlayerPreferenceStore preferences) {
        this.plugin = plugin;
        this.config = config;
        this.preferences = preferences;
    }

    public void start() {
        applyGamerules();
        updateTask = Bukkit.getScheduler().runTaskTimer(plugin, this::updateAllWorlds, 20L, config.updateIntervalTicks());
    }

    public void stop() {
        if (updateTask != null) {
            updateTask.cancel();
            updateTask = null;
        }
        for (BukkitTask task : smoothTasks.values()) {
            task.cancel();
        }
        smoothTasks.clear();
        pendingUpdates.clear();
        scheduledUpdateWorlds.clear();
        removeBossBars();
        restoreGamerulesIfNeeded();
    }

    public void reload(SleepPlusConfig config) {
        boolean wasManagingGamerules = this.config.manageGamerule();
        this.config = config;
        if (updateTask != null) {
            updateTask.cancel();
        }
        pendingUpdates.clear();
        scheduledUpdateWorlds.clear();
        removeBossBars();
        if (wasManagingGamerules && !config.manageGamerule()) {
            restoreOriginalGamerules();
        }
        applyGamerules();
        updateTask = Bukkit.getScheduler().runTaskTimer(plugin, this::updateAllWorlds, 20L, config.updateIntervalTicks());
        updateAllWorlds();
    }

    public SleepPlusConfig config() {
        return config;
    }

    public void applyGamerules() {
        if (!config.manageGamerule()) {
            return;
        }
        for (World world : Bukkit.getWorlds()) {
            applyGamerule(world);
        }
    }

    public void applyGamerule(World world) {
        if (!config.manageGamerule()) {
            restoreOriginalGamerule(world);
            return;
        }
        if (!config.settingsFor(world).enabled()) {
            restoreOriginalGamerule(world);
            return;
        }
        Integer current = world.getGameRuleValue(GameRules.PLAYERS_SLEEPING_PERCENTAGE);
        if (current != null) {
            originalGamerules.putIfAbsent(world.getName(), current);
        }
        if (!Integer.valueOf(config.managedGamerulePercentage()).equals(current)) {
            world.setGameRule(GameRules.PLAYERS_SLEEPING_PERCENTAGE, config.managedGamerulePercentage());
        }
        managedGameruleWorlds.add(world.getName());
    }

    public void restoreGamerulesIfNeeded() {
        if (!config.restoreGameruleOnDisable()) {
            return;
        }
        restoreOriginalGamerules();
    }

    private void restoreOriginalGamerules() {
        for (World world : Bukkit.getWorlds()) {
            restoreOriginalGamerule(world);
        }
    }

    private void restoreOriginalGamerule(World world) {
        if (!managedGameruleWorlds.remove(world.getName())) {
            return;
        }
        Integer original = originalGamerules.get(world.getName());
        if (original != null) {
            world.setGameRule(GameRules.PLAYERS_SLEEPING_PERCENTAGE, original);
        }
    }

    public void scheduleUpdate(World world) {
        scheduleUpdate(world, UpdateReason.PERIODIC, null);
    }

    public void scheduleUpdate(World world, UpdateReason reason, Player actor) {
        if (world == null) {
            return;
        }
        String worldName = world.getName();
        PendingUpdate next = new PendingUpdate(reason, actor);
        pendingUpdates.merge(worldName, next, PendingUpdate::merge);
        if (!scheduledUpdateWorlds.add(worldName)) {
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            scheduledUpdateWorlds.remove(worldName);
            PendingUpdate update = pendingUpdates.remove(worldName);
            World currentWorld = Bukkit.getWorld(worldName);
            if (currentWorld != null && update != null) {
                updateWorld(currentWorld, update.reason(), update.actor());
            }
        }, 1L);
    }

    public boolean shouldAllowRainBedEntry(Player player) {
        World world = player.getWorld();
        WorldSleepSettings settings = config.settingsFor(world);
        return settings.enabled()
                && config.allowRainBedEntry()
                && settings.clearWeather()
                && world.hasStorm()
                && !world.isThundering()
                && !isNight(world)
                && isEligible(player, settings);
    }

    public SleepStatus status(World world) {
        WorldSleepSettings settings = config.settingsFor(world);
        List<Player> eligiblePlayers = new ArrayList<>();
        List<Player> sleepingPlayers = new ArrayList<>();

        if (world != null) {
            for (Player player : world.getPlayers()) {
                if (isEligible(player, settings)) {
                    eligiblePlayers.add(player);
                    if (player.isSleeping()) {
                        sleepingPlayers.add(player);
                    }
                }
            }
        }

        boolean night = world != null && isNight(world);
        boolean weatherSleep = world != null
                && settings.clearWeather()
                && (world.isThundering() && config.thunderCountsAsSleepWindow()
                || world.hasStorm() && config.allowRainBedEntry());
        boolean sleepWindow = night || weatherSleep;
        int eligible = eligiblePlayers.size();
        int required = requiredSleepers(settings, eligible);
        String reason = inactiveReason(world, settings, eligible, sleepWindow);

        return new SleepStatus(
                world == null ? "unknown" : world.getName(),
                settings.enabled(),
                sleepWindow,
                night,
                weatherSleep,
                eligible,
                sleepingPlayers.size(),
                required,
                settings.percentage(),
                eligiblePlayers,
                sleepingPlayers,
                reason
        );
    }

    public boolean forceSkip(World world, SkipMode mode) {
        if (world == null) {
            return false;
        }
        cancelSkip(world, false);
        SleepStatus status = status(world);
        boolean advanceTime = status.night();
        boolean clearWeather = config.settingsFor(world).clearWeather() && (world.hasStorm() || world.isThundering());
        if (!advanceTime && !clearWeather) {
            return false;
        }
        startSkip(world, status, mode, true);
        return true;
    }

    public boolean cancelSkip(World world, boolean notify) {
        if (world == null) {
            return false;
        }
        BukkitTask task = smoothTasks.remove(world.getName());
        if (task == null) {
            return false;
        }
        task.cancel();
        clearBossBar(world);
        if (notify) {
            SleepStatus status = status(world);
            broadcast(status, "skip-cancelled", placeholders(status));
        }
        return true;
    }

    public boolean isIgnoring(Player player) {
        return preferences.isIgnored(player.getUniqueId());
    }

    public boolean isIgnoring(UUID uuid) {
        return preferences.isIgnored(uuid);
    }

    public void setIgnoring(Player player, boolean ignored) {
        preferences.setIgnored(player, ignored);
        scheduleUpdate(player.getWorld());
    }

    public void sendStatus(CommandSender sender, World world) {
        SleepStatus status = status(world);
        Map<String, String> placeholders = placeholders(status);
        if (status.active()) {
            send(sender, "status-active", placeholders);
        } else {
            send(sender, "status-inactive", placeholders);
        }
    }

    public void sendList(CommandSender sender, World world) {
        SleepStatus status = status(world);
        Map<String, String> placeholders = new HashMap<>(placeholders(status));
        placeholders.put("sleepers", playerNames(status.sleepingPlayers()));
        placeholders.put("eligible_list", playerNames(status.eligiblePlayers()));
        send(sender, "list-header", placeholders);
    }

    public void send(CommandSender sender, String key, Map<String, String> placeholders) {
        sender.sendMessage(Text.color(config.prefix() + Text.render(config.message(key), placeholders)));
    }

    private void updateAllWorlds() {
        for (World world : Bukkit.getWorlds()) {
            updateWorld(world, UpdateReason.PERIODIC, null);
        }
    }

    private void updateWorld(World world, UpdateReason reason, Player actor) {
        SleepStatus status = status(world);
        if (!status.active()) {
            clearBossBar(world);
            return;
        }

        Player eventActor = actor != null && actor.isOnline() && actor.getWorld().equals(world) ? actor : null;
        updateBossBar(world, status);
        sendActionBars(status);

        if (reason == UpdateReason.BED_ENTER && eventActor != null && eventActor.isSleeping() && config.broadcastBedEnter()) {
            Map<String, String> placeholders = new HashMap<>(placeholders(status));
            placeholders.put("player", eventActor.getName());
            broadcast(status, "bed-enter", placeholders);
            playSound(status, config.progressSound());
        } else if (reason == UpdateReason.BED_LEAVE && eventActor != null && config.broadcastBedLeave()) {
            Map<String, String> placeholders = new HashMap<>(placeholders(status));
            placeholders.put("player", eventActor.getName());
            broadcast(status, "bed-leave", placeholders);
        } else if (reason != UpdateReason.PERIODIC) {
            maybeBroadcastProgress(status);
        }

        if (status.thresholdMet()) {
            maybeStartSkip(world, status);
        }
    }

    private void maybeStartSkip(World world, SleepStatus status) {
        if (smoothTasks.containsKey(world.getName())) {
            return;
        }
        long now = System.currentTimeMillis();
        long cooldownUntil = cooldownUntilMillis.getOrDefault(world.getName(), 0L);
        if (now < cooldownUntil) {
            return;
        }

        SleepThresholdReachedEvent event = new SleepThresholdReachedEvent(
                world,
                status.sleeping(),
                status.required(),
                status.eligible(),
                status.percentage(),
                playerIds(status.sleepingPlayers())
        );
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return;
        }

        startSkip(world, status, config.skipMode(), false);
    }

    private void startSkip(World world, SleepStatus status, SkipMode mode, boolean forced) {
        if (smoothTasks.containsKey(world.getName())) {
            return;
        }
        cooldownUntilMillis.put(world.getName(), System.currentTimeMillis() + config.cooldownSeconds() * 1000L);
        Set<UUID> sleepers = playerIds(status.sleepingPlayers());
        boolean advanceTime = status.night();

        Map<String, String> thresholdPlaceholders = new HashMap<>(placeholders(status));
        thresholdPlaceholders.put("skip_type", advanceTime ? "the night" : "the weather");
        if (!forced) {
            broadcast(status, "threshold-reached", thresholdPlaceholders);
        }

        if (mode == SkipMode.INSTANT || !advanceTime) {
            finishSkip(world, status, sleepers, advanceTime, forced);
            return;
        }

        BukkitTask task = new BukkitRunnable() {
            private int elapsedTicks;

            @Override
            public void run() {
                SleepStatus current = status(world);
                if (config.cancelSmoothIfThresholdLost() && !forced && !current.thresholdMet()) {
                    broadcast(current, "smooth-cancelled", placeholders(current));
                    smoothTasks.remove(world.getName());
                    clearBossBar(world);
                    cancel();
                    return;
                }

                long remaining = TimeFormatter.ticksUntil(world.getTime(), config.targetTime());
                if (remaining <= 10L || elapsedTicks >= config.smoothDurationTicks()) {
                    smoothTasks.remove(world.getName());
                    finishSkip(world, current, sleepers, true, forced);
                    cancel();
                    return;
                }

                int ticksLeft = Math.max(1, config.smoothDurationTicks() - elapsedTicks);
                long step = Math.max(1L, Math.min(config.smoothMaxStepPerTick(), (long) Math.ceil(remaining / (double) ticksLeft)));
                world.setFullTime(world.getFullTime() + step);
                elapsedTicks++;
                updateBossBar(world, current);
            }
        }.runTaskTimer(plugin, 1L, 1L);

        smoothTasks.put(world.getName(), task);
    }

    private void finishSkip(World world, SleepStatus status, Collection<UUID> sleepers, boolean advanceTime, boolean forced) {
        long before = world.getTime();
        WorldSleepSettings settings = config.settingsFor(world);
        if (advanceTime) {
            world.setFullTime(world.getFullTime() + TimeFormatter.ticksUntil(world.getTime(), config.targetTime()));
        }

        boolean clearedWeather = false;
        if (settings.clearWeather() && (world.hasStorm() || world.isThundering())) {
            world.setStorm(false);
            world.setThundering(false);
            int durationTicks = config.weatherClearDurationSeconds() * 20;
            world.setWeatherDuration(durationTicks);
            world.setThunderDuration(durationTicks);
            clearedWeather = true;
        }

        resetPhantoms(world, sleepers);
        if (config.wakeSleepers()) {
            wakeSleepers(world);
        }
        clearBossBar(world);
        playSound(status, config.skipSound());

        SleepStatus finalStatus = status(world);
        if (config.broadcastSkip()) {
            broadcast(finalStatus, forced ? "force-skipped" : "night-skipped", placeholders(status));
        }
        Bukkit.getPluginManager().callEvent(new SleepNightSkippedEvent(
                world,
                before,
                world.getTime(),
                advanceTime,
                clearedWeather,
                Set.copyOf(sleepers)
        ));
    }

    private void resetPhantoms(World world, Collection<UUID> sleepers) {
        PhantomResetMode mode = config.phantomResetMode();
        if (mode == PhantomResetMode.NONE) {
            return;
        }

        Set<UUID> targetIds = new HashSet<>();
        if (mode == PhantomResetMode.SLEEPERS) {
            targetIds.addAll(sleepers);
        } else if (mode == PhantomResetMode.ELIGIBLE) {
            for (Player player : status(world).eligiblePlayers()) {
                targetIds.add(player.getUniqueId());
            }
        } else if (mode == PhantomResetMode.WORLD) {
            for (Player player : world.getPlayers()) {
                targetIds.add(player.getUniqueId());
            }
        }

        for (Player player : world.getPlayers()) {
            if (targetIds.contains(player.getUniqueId())) {
                player.setStatistic(Statistic.TIME_SINCE_REST, 0);
            }
        }
    }

    private void wakeSleepers(World world) {
        for (Player player : world.getPlayers()) {
            if (player.isSleeping()) {
                player.wakeup(false);
            }
        }
    }

    private int requiredSleepers(WorldSleepSettings settings, int eligible) {
        if (!settings.enabled() || eligible < settings.minEligible()) {
            return 0;
        }
        int percentageRequired = (int) Math.ceil(eligible * (settings.percentage() / 100.0D));
        return Math.min(eligible, Math.max(settings.minSleeping(), percentageRequired));
    }

    private String inactiveReason(World world, WorldSleepSettings settings, int eligible, boolean sleepWindow) {
        if (world == null) {
            return "unknown world";
        }
        if (!config.enabled()) {
            return "plugin disabled";
        }
        if (!settings.enabled()) {
            return "world disabled";
        }
        if (eligible < settings.minEligible()) {
            return "not enough eligible players";
        }
        if (!sleepWindow) {
            return "daytime";
        }
        return "waiting";
    }

    private boolean isEligible(Player player, WorldSleepSettings settings) {
        if (!settings.enabled()) {
            return false;
        }
        if (preferences.isIgnored(player.getUniqueId())) {
            return false;
        }
        if (!config.exemptPermission().isBlank() && player.hasPermission(config.exemptPermission())) {
            return false;
        }
        if (config.ignoreSleepingIgnored() && player.isSleepingIgnored()) {
            return false;
        }
        if (config.ignoreSpectators() && player.getGameMode() == GameMode.SPECTATOR) {
            return false;
        }
        if (config.ignoreCreative() && player.getGameMode() == GameMode.CREATIVE) {
            return false;
        }
        if (config.ignoreDead() && player.isDead()) {
            return false;
        }
        return !config.ignoreVanished() || !isVanished(player);
    }

    private boolean isVanished(Player player) {
        if (player.hasMetadata("vanished")) {
            for (MetadataValue value : player.getMetadata("vanished")) {
                if (value.asBoolean()) {
                    return true;
                }
            }
        }
        for (Player viewer : player.getWorld().getPlayers()) {
            if (viewer != player && !viewer.canSee(player)) {
                return true;
            }
        }
        return false;
    }

    private boolean isNight(World world) {
        long time = TimeFormatter.normalize(world.getTime());
        int start = config.nightStartTick();
        int end = config.nightEndTick();
        if (start <= end) {
            return time >= start && time <= end;
        }
        return time >= start || time <= end;
    }

    private void updateBossBar(World world, SleepStatus status) {
        if (!config.bossbarEnabled()) {
            clearBossBar(world);
            return;
        }

        BossBar bar = bossBars.computeIfAbsent(world.getName(), ignored -> Bukkit.createBossBar(
                "",
                config.bossbarColor(),
                config.bossbarStyle()
        ));
        bar.setVisible(true);
        bar.setTitle(Text.color(Text.render(config.message("bossbar-progress"), placeholders(status))));
        bar.setProgress(Math.max(0.0D, Math.min(1.0D, status.required() <= 0 ? 0.0D : status.sleeping() / (double) status.required())));

        Set<UUID> visiblePlayers = new HashSet<>();
        for (Player player : status.eligiblePlayers()) {
            if (player.hasPermission("sleepplus.notify")) {
                visiblePlayers.add(player.getUniqueId());
                bar.addPlayer(player);
            }
        }
        for (Player player : new ArrayList<>(bar.getPlayers())) {
            if (!visiblePlayers.contains(player.getUniqueId())) {
                bar.removePlayer(player);
            }
        }
    }

    private void clearBossBar(World world) {
        BossBar bar = bossBars.remove(world.getName());
        if (bar != null) {
            bar.removeAll();
            bar.setVisible(false);
        }
    }

    private void removeBossBars() {
        for (BossBar bar : bossBars.values()) {
            bar.removeAll();
            bar.setVisible(false);
        }
        bossBars.clear();
    }

    private void sendActionBars(SleepStatus status) {
        if (!config.progressActionbar() || status.sleeping() <= 0) {
            return;
        }
        String message = Text.color(Text.render(config.message("actionbar-progress"), placeholders(status)));
        for (Player player : status.eligiblePlayers()) {
            if (player.hasPermission("sleepplus.notify")) {
                player.sendActionBar(message);
            }
        }
    }

    private void maybeBroadcastProgress(SleepStatus status) {
        if (!config.progressChat() || status.sleeping() <= 0) {
            return;
        }
        long now = System.currentTimeMillis();
        long last = lastProgressChatMillis.getOrDefault(status.worldName(), 0L);
        if (now - last < config.progressChatCooldownSeconds() * 1000L) {
            return;
        }
        lastProgressChatMillis.put(status.worldName(), now);
        broadcast(status, "progress-chat", placeholders(status));
    }

    private void broadcast(SleepStatus status, String key, Map<String, String> placeholders) {
        String template = config.message(key);
        if (template.isBlank()) {
            return;
        }
        String message = Text.color(config.prefix() + Text.render(template, placeholders));
        for (Player player : status.eligiblePlayers()) {
            if (player.hasPermission("sleepplus.notify")) {
                player.sendMessage(message);
            }
        }
        if (config.broadcastConsole()) {
            Bukkit.getConsoleSender().sendMessage(Text.color("[SleepPlus] " + Text.render(template, placeholders)));
        }
    }

    private void playSound(SleepStatus status, SoundSettings sound) {
        if (!sound.enabled() || sound.key().isBlank()) {
            return;
        }
        for (Player player : status.eligiblePlayers()) {
            if (player.hasPermission("sleepplus.notify")) {
                player.playSound(player.getLocation(), sound.key(), sound.category(), sound.volume(), sound.pitch());
            }
        }
    }

    private Set<UUID> playerIds(Collection<Player> players) {
        Set<UUID> ids = new HashSet<>();
        for (Player player : players) {
            ids.add(player.getUniqueId());
        }
        return ids;
    }

    private Map<String, String> placeholders(SleepStatus status) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("world", status.worldName());
        placeholders.put("sleeping", Integer.toString(status.sleeping()));
        placeholders.put("required", Integer.toString(status.required()));
        placeholders.put("eligible", Integer.toString(status.eligible()));
        placeholders.put("percentage", Integer.toString(status.percentage()));
        placeholders.put("progress", Integer.toString(status.progressPercent()));
        placeholders.put("time", clock(status.worldName()));
        placeholders.put("reason", status.inactiveReason());
        placeholders.put("sleepers", playerNames(status.sleepingPlayers()));
        placeholders.put("eligible_list", playerNames(status.eligiblePlayers()));
        return placeholders;
    }

    private String clock(String worldName) {
        World world = Bukkit.getWorld(worldName);
        return world == null ? "unknown" : TimeFormatter.clock(world.getTime());
    }

    private String playerNames(Collection<Player> players) {
        List<String> names = players.stream()
                .map(Player::getName)
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
        return Text.plainList(names, "none");
    }

    private record PendingUpdate(UpdateReason reason, Player actor) {
        private PendingUpdate merge(PendingUpdate next) {
            if (next.reason.priority >= reason.priority) {
                return next;
            }
            if (actor == null && next.actor != null) {
                return new PendingUpdate(reason, next.actor);
            }
            return this;
        }
    }

    public enum UpdateReason {
        PERIODIC(0),
        PLAYER_CHANGE(1),
        WORLD_CHANGE(1),
        WEATHER_CHANGE(2),
        BED_LEAVE(4),
        BED_ENTER(4);

        private final int priority;

        UpdateReason(int priority) {
            this.priority = priority;
        }
    }
}
