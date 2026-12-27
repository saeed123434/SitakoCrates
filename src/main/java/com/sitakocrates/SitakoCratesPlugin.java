package com.sitakocrates;

import com.sitakocrates.command.CrateCommand;
import com.sitakocrates.listener.CrateListener;
import com.sitakocrates.manager.CrateManager;
import com.sitakocrates.manager.DataManager;
import com.sitakocrates.manager.MassOpenManager;
import com.sitakocrates.manager.VisualManager;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

public class SitakoCratesPlugin
extends JavaPlugin {
    private static SitakoCratesPlugin instance;
    private DataManager dataManager;
    private CrateManager crateManager;
    private VisualManager visualManager;
    private MassOpenManager massOpenManager;

    public static SitakoCratesPlugin getInstance() {
        return instance;
    }

    public void onEnable() {
        instance = this;
        this.dataManager = new DataManager(this);
        this.dataManager.loadData();
        this.crateManager = new CrateManager(this);
        this.crateManager.loadCrates();
        this.visualManager = new VisualManager(this);
        this.visualManager.respawnHolograms();
        this.visualManager.startIdleParticleHelixTask();
        this.massOpenManager = new MassOpenManager(this);
        CrateCommand crateCommand = new CrateCommand(this);
        PluginCommand command = this.getCommand("crate");
        if (command != null) {
            command.setExecutor((CommandExecutor)crateCommand);
            command.setTabCompleter((TabCompleter)crateCommand);
        } else {
            this.getLogger().severe("Command 'crate' is not registered in plugin.yml!");
        }
        PluginCommand cratesCommand = this.getCommand("crates");
        if (cratesCommand != null) {
            cratesCommand.setExecutor((CommandExecutor)crateCommand);
            cratesCommand.setTabCompleter((TabCompleter)crateCommand);
        }
        this.getServer().getPluginManager().registerEvents((Listener)new CrateListener(this), (Plugin)this);
        this.getLogger().info("==========================================");
        this.getLogger().info(" SitakoCrates (SitakoCratesPlugin) v" + this.getDescription().getVersion());
        this.getLogger().info(" Paper 1.20.1 / Java 17 / Adventure API");
        this.getLogger().info(" Loaded " + this.crateManager.getAllCrates().size() + " active crates.");
        this.getLogger().info(" Non-Duplicate Knockout System Active");
        this.getLogger().info(" Virtual Keys & Webstore Integration Active");
        this.getLogger().info("==========================================");
    }

    public void onDisable() {
        if (this.visualManager != null) {
            this.visualManager.removeAllHolograms();
        }
        if (this.crateManager != null) {
            this.crateManager.saveCrates(false);
        }
        if (this.dataManager != null) {
            this.dataManager.saveData(false);
        }
        this.getLogger().info("SitakoCrates disabled cleanly.");
        instance = null;
    }

    public DataManager getDataManager() {
        return this.dataManager;
    }

    public CrateManager getCrateManager() {
        return this.crateManager;
    }

    public VisualManager getVisualManager() {
        return this.visualManager;
    }

    public MassOpenManager getMassOpenManager() {
        return this.massOpenManager;
    }
}

