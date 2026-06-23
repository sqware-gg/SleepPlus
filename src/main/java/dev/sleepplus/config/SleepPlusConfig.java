package dev.sleepplus.config;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public final class SleepPlusConfig {
    private final JavaPlugin plugin;

    private boolean enabled;
    private int percentage;
    private int minSleeping;
    private int minEligible;
    private boolean onlyOverworld;
    private boolean ignoreSleepingIgnored;
    private boolean ignoreSpectators;
    private boolean ignoreCreative;
    private boolean ignoreDead;
    private boolean ignoreVanished;
    private String exemptPermission;
    private int nightStartTick;
    private int nightEndTick;
    private boolean thunderCountsAsSleepWindow;
    private boolean allowRainBedEntry;
    private SkipMode skipMode;
    private int targetTime;
    private boolean clearWeather;
    private int weatherClearDurationSeconds;
    private boolean wakeSleepers;
    private PhantomResetMode phantomResetMode;
    private int cooldownSeconds;
    private boolean cancelSmoothIfThresholdLost;
    private int smoothDurationTicks;
    private int smoothMaxStepPerTick;
    private boolean manageGamerule;
    private int managedGamerulePercentage;
    private boolean restoreGameruleOnDisable;
    private int updateIntervalTicks;
    private boolean progressActionbar;
    private boolean progressChat;
    private int progressChatCooldownSeconds;
    private boolean broadcastBedEnter;
    private boolean broadcastBedLeave;
    private boolean broadcastSkip;
    private boolean broadcastConsole;
    private boolean bossbarEnabled;
    private BarColor bossbarColor;
    private BarStyle bossbarStyle;
    private SoundSettings progressSound;
    private SoundSettings skipSound;
    private boolean placeholdersEnabled;
    private Set<String> enabledWorlds;
    private Set<String> disabledWorlds;
    private Map<String, WorldOverride> worldOverrides;
    private Map<String, String> messages;

    public SleepPlusConfig(JavaPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        plugin.reloadConfig();

        enabled = bool("sleep.enabled", true);
        percentage = boundedInt("sleep.percentage", 35, 1, 100);
        minSleeping = boundedInt("sleep.min-sleeping", 1, 1, 1000);
        minEligible = boundedInt("sleep.min-eligible", 1, 1, 1000);
        onlyOverworld = bool("sleep.only-overworld", true);
        ignoreSleepingIgnored = bool("sleep.ignore-sleeping-ignored", true);
        ignoreSpectators = bool("sleep.ignore-spectators", true);
        ignoreCreative = bool("sleep.ignore-creative", false);
        ignoreDead = bool("sleep.ignore-dead", true);
        ignoreVanished = bool("sleep.ignore-vanished", true);
        exemptPermission = string("sleep.exempt-permission", "sleepplus.exempt");

        nightStartTick = boundedInt("night.start-tick", 12542, 0, 23999);
        nightEndTick = boundedInt("night.end-tick", 23460, 0, 23999);
        thunderCountsAsSleepWindow = bool("weather.thunder-counts-as-sleep-window", true);
        allowRainBedEntry = bool("weather.allow-rain-bed-entry", false);

        skipMode = enumValue(SkipMode.class, "skip.mode", SkipMode.SMOOTH);
        targetTime = boundedInt("skip.target-time", 0, 0, 23999);
        clearWeather = bool("skip.clear-weather", true);
        weatherClearDurationSeconds = boundedInt("skip.weather-clear-duration-seconds", 600, 0, 86_400);
        wakeSleepers = bool("skip.wake-sleepers", true);
        phantomResetMode = enumValue(PhantomResetMode.class, "skip.reset-phantoms", PhantomResetMode.SLEEPERS);
        cooldownSeconds = boundedInt("skip.cooldown-seconds", 8, 0, 3600);
        cancelSmoothIfThresholdLost = bool("skip.cancel-smooth-if-threshold-lost", false);
        smoothDurationTicks = boundedInt("skip.smooth.duration-ticks", 120, 1, 20 * 60);
        smoothMaxStepPerTick = boundedInt("skip.smooth.max-step-per-tick", 300, 1, 24000);

        manageGamerule = bool("vanilla.manage-gamerule", true);
        managedGamerulePercentage = boundedInt("vanilla.managed-percentage", 101, 0, 200);
        restoreGameruleOnDisable = bool("vanilla.restore-percentage-on-disable", false);

        updateIntervalTicks = boundedInt("notifications.update-interval-ticks", 20, 1, 20 * 60);
        progressActionbar = bool("notifications.progress-actionbar", true);
        progressChat = bool("notifications.progress-chat", true);
        progressChatCooldownSeconds = boundedInt("notifications.progress-chat-cooldown-seconds", 15, 0, 3600);
        broadcastBedEnter = bool("notifications.broadcast-bed-enter", true);
        broadcastBedLeave = bool("notifications.broadcast-bed-leave", false);
        broadcastSkip = bool("notifications.broadcast-skip", true);
        broadcastConsole = bool("notifications.broadcast-console", true);
        bossbarEnabled = bool("notifications.bossbar.enabled", true);
        bossbarColor = enumValue(BarColor.class, "notifications.bossbar.color", BarColor.BLUE);
        bossbarStyle = enumValue(BarStyle.class, "notifications.bossbar.style", BarStyle.SEGMENTED_10);

        progressSound = readSound("sound.progress", false, "block.note_block.harp", SoundCategory.PLAYERS, 0.45F, 1.4F);
        skipSound = readSound("sound.skip", true, "entity.player.levelup", SoundCategory.PLAYERS, 0.55F, 1.25F);

        placeholdersEnabled = bool("placeholders.enabled", true);
        enabledWorlds = normalizedSet("worlds.enabled");
        disabledWorlds = normalizedSet("worlds.disabled");
        worldOverrides = readWorldOverrides();
        messages = readMessages();
    }

    public WorldSleepSettings settingsFor(World world) {
        boolean worldEnabled = enabled;
        int worldPercentage = percentage;
        int worldMinSleeping = minSleeping;
        int worldMinEligible = minEligible;
        boolean worldClearWeather = clearWeather;

        if (world == null) {
            return new WorldSleepSettings(false, worldPercentage, worldMinSleeping, worldMinEligible, worldClearWeather);
        }

        String key = normalize(world.getName());
        if (onlyOverworld && world.getEnvironment() != World.Environment.NORMAL) {
            worldEnabled = false;
        }
        if (!enabledWorlds.isEmpty() && !enabledWorlds.contains(key)) {
            worldEnabled = false;
        }
        if (disabledWorlds.contains(key)) {
            worldEnabled = false;
        }

        WorldOverride override = worldOverrides.get(key);
        if (override != null) {
            if (enabled && override.enabled() != null) {
                worldEnabled = override.enabled();
            }
            if (override.percentage() != null) {
                worldPercentage = override.percentage();
            }
            if (override.minSleeping() != null) {
                worldMinSleeping = override.minSleeping();
            }
            if (override.minEligible() != null) {
                worldMinEligible = override.minEligible();
            }
            if (override.clearWeather() != null) {
                worldClearWeather = override.clearWeather();
            }
        }

        return new WorldSleepSettings(worldEnabled, worldPercentage, worldMinSleeping, worldMinEligible, worldClearWeather);
    }

    private Map<String, WorldOverride> readWorldOverrides() {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("worlds.overrides");
        if (section == null) {
            return Map.of();
        }

        Map<String, WorldOverride> overrides = new HashMap<>();
        for (String world : section.getKeys(false)) {
            ConfigurationSection worldSection = section.getConfigurationSection(world);
            if (worldSection == null) {
                continue;
            }
            overrides.put(normalize(world), new WorldOverride(
                    optionalBoolean(worldSection, "enabled"),
                    optionalInt(worldSection, "percentage", 1, 100),
                    optionalInt(worldSection, "min-sleeping", 1, 1000),
                    optionalInt(worldSection, "min-eligible", 1, 1000),
                    optionalBoolean(worldSection, "clear-weather")
            ));
        }
        return Map.copyOf(overrides);
    }

    private Map<String, String> readMessages() {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("messages");
        if (section == null) {
            return Map.of();
        }
        Map<String, String> loaded = new HashMap<>();
        for (String key : section.getKeys(false)) {
            loaded.put(key, section.getString(key, ""));
        }
        return Map.copyOf(loaded);
    }

    private SoundSettings readSound(
            String path,
            boolean enabled,
            String key,
            SoundCategory category,
            float volume,
            float pitch
    ) {
        return new SoundSettings(
                bool(path + ".enabled", enabled),
                string(path + ".key", key),
                enumValue(SoundCategory.class, path + ".category", category),
                (float) plugin.getConfig().getDouble(path + ".volume", volume),
                (float) plugin.getConfig().getDouble(path + ".pitch", pitch)
        );
    }

    private boolean bool(String path, boolean fallback) {
        return plugin.getConfig().getBoolean(path, fallback);
    }

    private String string(String path, String fallback) {
        FileConfiguration config = plugin.getConfig();
        String value = config.getString(path, fallback);
        return value == null ? fallback : value.trim();
    }

    private int boundedInt(String path, int fallback, int min, int max) {
        int value = plugin.getConfig().getInt(path, fallback);
        return Math.max(min, Math.min(max, value));
    }

    private <E extends Enum<E>> E enumValue(Class<E> type, String path, E fallback) {
        String value = string(path, fallback.name()).toUpperCase(Locale.ROOT).replace('-', '_');
        try {
            return Enum.valueOf(type, value);
        } catch (IllegalArgumentException ignored) {
            plugin.getLogger().warning(path + " has invalid value '" + value + "'. Falling back to " + fallback.name() + ".");
            return fallback;
        }
    }

    private Set<String> normalizedSet(String path) {
        List<String> values = plugin.getConfig().getStringList(path);
        Set<String> normalized = new HashSet<>();
        for (String value : values) {
            String key = normalize(value);
            if (!key.isEmpty()) {
                normalized.add(key);
            }
        }
        return Set.copyOf(normalized);
    }

    private Boolean optionalBoolean(ConfigurationSection section, String path) {
        return section.contains(path) ? section.getBoolean(path) : null;
    }

    private Integer optionalInt(ConfigurationSection section, String path, int min, int max) {
        if (!section.contains(path)) {
            return null;
        }
        return Math.max(min, Math.min(max, section.getInt(path)));
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    public boolean enabled() {
        return enabled;
    }

    public boolean ignoreSleepingIgnored() {
        return ignoreSleepingIgnored;
    }

    public boolean ignoreSpectators() {
        return ignoreSpectators;
    }

    public boolean ignoreCreative() {
        return ignoreCreative;
    }

    public boolean ignoreDead() {
        return ignoreDead;
    }

    public boolean ignoreVanished() {
        return ignoreVanished;
    }

    public String exemptPermission() {
        return exemptPermission;
    }

    public int nightStartTick() {
        return nightStartTick;
    }

    public int nightEndTick() {
        return nightEndTick;
    }

    public boolean thunderCountsAsSleepWindow() {
        return thunderCountsAsSleepWindow;
    }

    public boolean allowRainBedEntry() {
        return allowRainBedEntry;
    }

    public SkipMode skipMode() {
        return skipMode;
    }

    public int targetTime() {
        return targetTime;
    }

    public int weatherClearDurationSeconds() {
        return weatherClearDurationSeconds;
    }

    public boolean wakeSleepers() {
        return wakeSleepers;
    }

    public PhantomResetMode phantomResetMode() {
        return phantomResetMode;
    }

    public int cooldownSeconds() {
        return cooldownSeconds;
    }

    public boolean cancelSmoothIfThresholdLost() {
        return cancelSmoothIfThresholdLost;
    }

    public int smoothDurationTicks() {
        return smoothDurationTicks;
    }

    public int smoothMaxStepPerTick() {
        return smoothMaxStepPerTick;
    }

    public boolean manageGamerule() {
        return manageGamerule;
    }

    public int managedGamerulePercentage() {
        return managedGamerulePercentage;
    }

    public boolean restoreGameruleOnDisable() {
        return restoreGameruleOnDisable;
    }

    public int updateIntervalTicks() {
        return updateIntervalTicks;
    }

    public boolean progressActionbar() {
        return progressActionbar;
    }

    public boolean progressChat() {
        return progressChat;
    }

    public int progressChatCooldownSeconds() {
        return progressChatCooldownSeconds;
    }

    public boolean broadcastBedEnter() {
        return broadcastBedEnter;
    }

    public boolean broadcastBedLeave() {
        return broadcastBedLeave;
    }

    public boolean broadcastSkip() {
        return broadcastSkip;
    }

    public boolean broadcastConsole() {
        return broadcastConsole;
    }

    public boolean bossbarEnabled() {
        return bossbarEnabled;
    }

    public BarColor bossbarColor() {
        return bossbarColor;
    }

    public BarStyle bossbarStyle() {
        return bossbarStyle;
    }

    public SoundSettings progressSound() {
        return progressSound;
    }

    public SoundSettings skipSound() {
        return skipSound;
    }

    public boolean placeholdersEnabled() {
        return placeholdersEnabled;
    }

    public String prefix() {
        return message("prefix");
    }

    public String message(String key) {
        return messages.getOrDefault(key, "");
    }

    public enum SkipMode {
        SMOOTH,
        INSTANT
    }

    public enum PhantomResetMode {
        SLEEPERS,
        ELIGIBLE,
        WORLD,
        NONE
    }

    public record WorldSleepSettings(
            boolean enabled,
            int percentage,
            int minSleeping,
            int minEligible,
            boolean clearWeather
    ) {
    }

    public record SoundSettings(
            boolean enabled,
            String key,
            SoundCategory category,
            float volume,
            float pitch
    ) {
    }

    private record WorldOverride(
            Boolean enabled,
            Integer percentage,
            Integer minSleeping,
            Integer minEligible,
            Boolean clearWeather
    ) {
    }
}
