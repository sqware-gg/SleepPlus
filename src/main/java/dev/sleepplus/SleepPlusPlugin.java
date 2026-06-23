package dev.sleepplus;

import dev.sleepplus.command.SleepCommand;
import dev.sleepplus.command.SleepPlusCommand;
import dev.sleepplus.config.ConfigReferenceWriter;
import dev.sleepplus.config.SleepPlusConfig;
import dev.sleepplus.listener.SleepListener;
import dev.sleepplus.sleep.PlayerPreferenceStore;
import dev.sleepplus.sleep.SleepService;
import java.lang.reflect.InvocationTargetException;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class SleepPlusPlugin extends JavaPlugin {
    private SleepPlusConfig sleepConfig;
    private PlayerPreferenceStore preferenceStore;
    private SleepService sleepService;
    private Object placeholderExpansion;

    @Override
    public void onEnable() {
        ConfigReferenceWriter.saveDefaultAndReferenceIfNeeded(this);

        sleepConfig = new SleepPlusConfig(this);
        preferenceStore = new PlayerPreferenceStore(this);
        sleepService = new SleepService(this, sleepConfig, preferenceStore);

        getServer().getPluginManager().registerEvents(new SleepListener(sleepService), this);
        registerCommands();

        sleepService.start();
        registerPlaceholderApiExpansion();
    }

    @Override
    public void onDisable() {
        unregisterPlaceholderApiExpansion();
        if (sleepService != null) {
            sleepService.stop();
        }
        if (preferenceStore != null) {
            preferenceStore.save();
        }
    }

    public void reloadPlugin() {
        ConfigReferenceWriter.saveDefaultAndReferenceIfNeeded(this);
        sleepConfig.reload();
        preferenceStore.reload();
        sleepService.reload(sleepConfig);
        unregisterPlaceholderApiExpansion();
        registerPlaceholderApiExpansion();
    }

    private void registerCommands() {
        SleepCommand sleepCommand = new SleepCommand(sleepService);
        PluginCommand sleep = getCommand("sleep");
        if (sleep != null) {
            sleep.setExecutor(sleepCommand);
            sleep.setTabCompleter(sleepCommand);
        }

        SleepPlusCommand adminCommand = new SleepPlusCommand(this, sleepService);
        PluginCommand admin = getCommand("sleepplus");
        if (admin != null) {
            admin.setExecutor(adminCommand);
            admin.setTabCompleter(adminCommand);
        }
    }

    private void registerPlaceholderApiExpansion() {
        if (!sleepConfig.placeholdersEnabled() || Bukkit.getPluginManager().getPlugin("PlaceholderAPI") == null) {
            return;
        }
        try {
            Class<?> expansionClass = Class.forName("dev.sleepplus.hook.PlaceholderApiExpansion");
            Object expansion = expansionClass
                    .getConstructor(JavaPlugin.class, SleepService.class)
                    .newInstance(this, sleepService);
            expansionClass.getMethod("register").invoke(expansion);
            placeholderExpansion = expansion;
            getLogger().info("Registered PlaceholderAPI placeholders.");
        } catch (ClassNotFoundException | NoSuchMethodException | InstantiationException
                 | IllegalAccessException | InvocationTargetException e) {
            getLogger().warning("Could not register PlaceholderAPI placeholders: " + e.getMessage());
        }
    }

    private void unregisterPlaceholderApiExpansion() {
        if (placeholderExpansion == null) {
            return;
        }
        try {
            placeholderExpansion.getClass().getMethod("unregister").invoke(placeholderExpansion);
        } catch (NoSuchMethodException | IllegalAccessException | InvocationTargetException e) {
            getLogger().warning("Could not unregister PlaceholderAPI placeholders: " + e.getMessage());
        } finally {
            placeholderExpansion = null;
        }
    }
}
