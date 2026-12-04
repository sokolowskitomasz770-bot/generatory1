package pl.ageneratory;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

final class Generators implements Listener {
    private final AGeneratory plugin;
    private final NamespacedKey wandKey;
    private final Set<String> waiting = new HashSet<>();

    Generators(AGeneratory plugin) {
        this.plugin = plugin;
        this.wandKey = new NamespacedKey(plugin, "wand");
    }

    private static String key(Block b) {
        return b.getWorld().getName() + ";" + b.getX() + ";" + b.getY() + ";" + b.getZ();
    }

    private static Block block(String key) {
        String[] s = key.split(";");
        World world = Bukkit.getWorld(s[0]);
        return world == null ? null
                : world.getBlockAt(Integer.parseInt(s[1]), Integer.parseInt(s[2]), Integer.parseInt(s[3]));
    }

    private String typeAt(Block b) {
        return plugin.data.getString("generatory." + key(b));
    }

    private Set<String> all() {
        var section = plugin.data.getConfigurationSection("generatory");
        return section == null ? Set.of() : section.getKeys(false);
    }

    int count(String type) {
        int n = 0;
        for (String key : all()) {
            if (type.equals(plugin.data.getString("generatory." + key))) n++;
        }
        return n;
    }

    private Material material(String type) {
        Material m = Material.matchMaterial(plugin.getConfig().getString("typy." + type + ".blok", "STONE"));
        return m != null && m.isBlock() ? m : Material.STONE;
    }

    private void place(String key) {
        Block b = block(key);
        String type = plugin.data.getString("generatory." + key);
        if (b != null && type != null) b.setType(material(type), false);
    }

    void refreshAll() {
        for (String key : all()) {
            if (!waiting.contains(key)) place(key);
        }
    }

    void restoreAll() {
        for (String key : waiting) place(key);
        waiting.clear();
    }

    void removeType(String type) {
        for (String key : new HashSet<>(all())) {
            if (type.equals(plugin.data.getString("generatory." + key))) {
                Block b = block(key);
                if (b != null) b.setType(Material.AIR);
                plugin.data.set("generatory." + key, null);
                waiting.remove(key);
            }
        }
        plugin.saveData();
    }

    void giveWand(Player p, String type) {
        ItemStack wand = new ItemStack(Material.BLAZE_ROD);
        ItemMeta meta = wand.getItemMeta();
        meta.setDisplayName("§6§lRóżdżka generatorów §7(" + type + ")");
        meta.setLore(java.util.List.of("§ePPM na blok §7- postaw generator",
                "§eLPM na generator §7- usuń", "§eShift + PPM §7- panel"));
        meta.getPersistentDataContainer().set(wandKey, PersistentDataType.STRING, type);
        wand.setItemMeta(meta);
        p.getInventory().addItem(wand);
        p.sendMessage("§aDostałeś różdżkę: " + type);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onWand(PlayerInteractEvent e) {
        ItemStack item = e.getItem();
        if (e.getHand() != EquipmentSlot.HAND || item == null || !item.hasItemMeta()) return;
        String type = item.getItemMeta().getPersistentDataContainer().get(wandKey, PersistentDataType.STRING);
        if (type == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (!p.hasPermission("ageneratory.admin")) return;
        boolean right = e.getAction() == Action.RIGHT_CLICK_BLOCK || e.getAction() == Action.RIGHT_CLICK_AIR;
        if (right && p.isSneaking()) {
            Bukkit.getScheduler().runTask(plugin, () -> plugin.menus.openList(p));
            return;
        }
        Block clicked = e.getClickedBlock();
        if (clicked == null) return;
        if (e.getAction() == Action.LEFT_CLICK_BLOCK) {
            if (typeAt(clicked) == null) return;
            waiting.remove(key(clicked));
            plugin.data.set("generatory." + key(clicked), null);
            clicked.setType(Material.AIR);
            p.sendMessage("§cUsunięto generator.");
        } else {
            Block target = clicked.getRelative(e.getBlockFace());
            if (!plugin.getTypes().contains(type)) {
                p.sendMessage("§cTen typ już nie istnieje.");
                return;
            }
            if (!target.getType().isAir() || typeAt(target) != null) {
                p.sendMessage("§cTu nie ma miejsca.");
                return;
            }
            plugin.data.set("generatory." + key(target), type);
            target.setType(material(type), false);
            p.sendMessage("§aPostawiono generator: " + type);
        }
        plugin.saveData();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Block b = e.getBlock();
        String type = typeAt(b);
        if (type == null) return;
        e.setCancelled(true);
        String key = key(b);
        if (waiting.contains(key)) return;
        Player p = e.getPlayer();
        String path = "typy." + type + ".";
        var c = plugin.getConfig();
        if (!c.getBoolean(path + "wlaczony")) {
            p.sendMessage("§cTen generator jest wyłączony.");
            return;
        }
        if (c.getBoolean(path + "wymaga_permisji") && !p.hasPermission("ageneratory.typ." + type)) {
            p.sendMessage("§cNie masz dostępu do tego generatora.");
            return;
        }
        int amount = ThreadLocalRandom.current().nextInt(100) < c.getInt(path + "szansa_x2") ? 2 : 1;
        if (plugin.flag(p, "sprzedaz", true)) {
            double money = c.getDouble(path + "kasa") * amount;
            plugin.pay(p, money);
            if (plugin.flag(p, "wiadomosci", true)) {
                p.sendActionBar(net.kyori.adventure.text.Component.text(
                        "+" + String.format(Locale.US, "%.2f", money) + "$" + (amount == 2 ? " (x2!)" : ""),
                        net.kyori.adventure.text.format.NamedTextColor.GREEN));
            }
        } else {
            ItemStack drop = new ItemStack(material(type), amount);
            if (!drop.getType().isItem()) return;
            if (plugin.flag(p, "do_eq", true)) {
                p.getInventory().addItem(drop).values()
                        .forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
            } else {
                b.getWorld().dropItemNaturally(b.getLocation().add(0.5, 1, 0.5), drop);
            }
        }
        p.giveExp(c.getInt(path + "xp"));
        plugin.addNumber(p, "wykopane", 1);
        if (plugin.flag(p, "dzwieki", true)) {
            p.playSound(p.getLocation(), "entity.experience_orb.pickup", 0.5f, 1.4f);
        }
        if (c.getBoolean(path + "czasteczki")) {
            b.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, b.getLocation().add(0.5, 1, 0.5), 8, 0.3, 0.3, 0.3);
        }
        Material empty = Material.matchMaterial(c.getString("blok_odnawiania", "BEDROCK"));
        b.setType(empty != null && empty.isBlock() ? empty : Material.BEDROCK, false);
        waiting.add(key);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (waiting.remove(key)) place(key);
        }, Math.max(1, c.getInt(path + "czas")) * 20L);
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) {
        e.blockList().removeIf(b -> typeAt(b) != null);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        e.blockList().removeIf(b -> typeAt(b) != null);
    }

    @EventHandler(ignoreCancelled = true)
    public void onExtend(BlockPistonExtendEvent e) {
        if (e.getBlocks().stream().anyMatch(b -> typeAt(b) != null)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onRetract(BlockPistonRetractEvent e) {
        if (e.getBlocks().stream().anyMatch(b -> typeAt(b) != null)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityChange(EntityChangeBlockEvent e) {
        if (typeAt(e.getBlock()) != null) e.setCancelled(true);
    }
}
