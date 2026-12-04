package pl.ageneratory;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.Locale;

public final class AGeneratory extends JavaPlugin {
    private File dataFile;
    YamlConfiguration data;
    Generators generators;
    Menus menus;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        dataFile = new File(getDataFolder(), "dane.yml");
        data = YamlConfiguration.loadConfiguration(dataFile);
        generators = new Generators(this);
        menus = new Menus(this);
        getServer().getPluginManager().registerEvents(generators, this);
        getServer().getPluginManager().registerEvents(menus, this);
        generators.refreshAll();
        getServer().getScheduler().runTaskTimer(this, this::saveData, 1200L, 1200L);
    }

    @Override
    public void onDisable() {
        if (generators != null) {
            getServer().getScheduler().cancelTasks(this);
            generators.restoreAll();
            saveData();
        }
    }

    void saveData() {
        try {
            data.save(dataFile);
        } catch (IOException e) {
            getLogger().severe("Nie udalo sie zapisac dane.yml: " + e.getMessage());
        }
    }

    boolean flag(Player p, String name, boolean def) {
        return data.getBoolean("gracze." + p.getUniqueId() + "." + name, def);
    }

    void toggleFlag(Player p, String name, boolean def) {
        data.set("gracze." + p.getUniqueId() + "." + name, !flag(p, name, def));
    }

    double number(Player p, String name) {
        return data.getDouble("gracze." + p.getUniqueId() + "." + name);
    }

    void addNumber(Player p, String name, double amount) {
        data.set("gracze." + p.getUniqueId() + "." + name, number(p, name) + amount);
    }

    void pay(Player p, double amount) {
        if (amount <= 0) return;
        addNumber(p, "zarobione", amount);
        String command = getConfig().getString("komenda_kasy", "");
        if (command.isBlank()) {
            addNumber(p, "kasa", amount);
        } else {
            getServer().dispatchCommand(getServer().getConsoleSender(), command
                    .replace("{gracz}", p.getName())
                    .replace("{kwota}", String.format(Locale.US, "%.2f", amount)));
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String name = command.getName().toLowerCase(Locale.ROOT);
        if (name.equals("ageneratory")) {
            if (!sender.hasPermission("ageneratory.admin")) {
                sender.sendMessage("§cBrak uprawnień.");
                return true;
            }
            if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
                reloadConfig();
                generators.refreshAll();
                sender.sendMessage("§aPrzeładowano.");
                return true;
            }
        }
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Tej komendy używa się w grze.");
            return true;
        }
        switch (name) {
            case "ustawienia" -> menus.openSettings(p);
            case "kasa" -> p.sendMessage("§aTwoja kasa z generatorów: §e"
                    + String.format(Locale.US, "%.2f", number(p, "kasa")) + "$");
            case "ageneratory" -> {
                if (args.length == 0) {
                    menus.openList(p);
                } else if (args[0].equalsIgnoreCase("wand") && !getTypes().isEmpty()) {
                    generators.giveWand(p, getTypes().iterator().next());
                } else if (args[0].equalsIgnoreCase("stworz") && args.length > 1) {
                    String id = args[1].toLowerCase(Locale.ROOT);
                    if (!id.matches("[a-z0-9_]{1,24}") || getTypes().contains(id)) {
                        p.sendMessage("§cZła albo zajęta nazwa (a-z, 0-9, _).");
                    } else {
                        createType(id);
                        menus.openEdit(p, id);
                    }
                } else {
                    p.sendMessage("§e/ageneratory [wand|stworz <nazwa>|reload]");
                }
            }
            default -> { }
        }
        return true;
    }

    java.util.Set<String> getTypes() {
        var section = getConfig().getConfigurationSection("typy");
        return section == null ? java.util.Set.of() : section.getKeys(false);
    }

    void createType(String id) {
        String path = "typy." + id + ".";
        getConfig().set(path + "blok", "COBBLESTONE");
        getConfig().set(path + "czas", 5);
        getConfig().set(path + "kasa", 2);
        getConfig().set(path + "xp", 0);
        getConfig().set(path + "szansa_x2", 0);
        getConfig().set(path + "wlaczony", true);
        getConfig().set(path + "wymaga_permisji", false);
        getConfig().set(path + "czasteczki", true);
        saveConfig();
    }
}
