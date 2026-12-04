package pl.ageneratory;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class Menus implements Listener {

    private static final class Holder implements InventoryHolder {
        final String kind;
        final String type;
        final List<String> types = new ArrayList<>();
        Inventory inventory;

        Holder(String kind, String type) {
            this.kind = kind;
            this.type = type;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final AGeneratory plugin;

    Menus(AGeneratory plugin) {
        this.plugin = plugin;
    }

    private Holder create(String kind, String type, int size, String title) {
        Holder h = new Holder(kind, type);
        h.inventory = Bukkit.createInventory(h, size, title);
        for (int i = 0; i < size; i++) {
            h.inventory.setItem(i, item(Material.GRAY_STAINED_GLASS_PANE, " "));
        }
        return h;
    }

    private static ItemStack item(Material m, String name, String... lore) {
        ItemStack stack = new ItemStack(m);
        ItemMeta meta = stack.getItemMeta();
        meta.setDisplayName(name);
        meta.setLore(List.of(lore));
        stack.setItemMeta(meta);
        return stack;
    }

    private Material icon(String type) {
        Material m = Material.matchMaterial(plugin.getConfig().getString("typy." + type + ".blok", "STONE"));
        return m != null && m.isItem() && !m.isAir() ? m : Material.STONE;
    }

    void openList(Player p) {
        Holder h = create("lista", null, 54, "§6§lGeneratory - admin");
        int slot = 0;
        for (String type : plugin.getTypes()) {
            if (slot >= 45) break;
            String path = "typy." + type + ".";
            h.types.add(type);
            h.inventory.setItem(slot++, item(icon(type), "§e§l" + type,
                    "§7Czas: §f" + plugin.getConfig().getInt(path + "czas") + "s",
                    "§7Kasa: §a" + plugin.getConfig().getDouble(path + "kasa") + "$",
                    "§7Postawione: §f" + plugin.generators.count(type),
                    "", "§eLPM §7- edytuj", "§ePPM §7- weź różdżkę"));
        }
        h.inventory.setItem(49, item(Material.EMERALD_BLOCK, "§a§l+ Nowy generator"));
        p.openInventory(h.inventory);
    }

    void openEdit(Player p, String type) {
        Holder h = create("edycja", type, 45, "§6§lEdycja: " + type);
        drawEdit(h);
        p.openInventory(h.inventory);
    }

    private void drawEdit(Holder h) {
        var c = plugin.getConfig();
        String path = "typy." + h.type + ".";
        Inventory inv = h.inventory;
        inv.setItem(4, item(icon(h.type), "§e§lBlok: " + c.getString(path + "blok"),
                "§7Kliknij blok w SWOIM ekwipunku,", "§7żeby go ustawić"));
        inv.setItem(11, number(Material.CLOCK, "§bCzas odnawiania", c.getInt(path + "czas") + "s"));
        inv.setItem(13, number(Material.GOLD_INGOT, "§aKasa za blok", c.getDouble(path + "kasa") + "$"));
        inv.setItem(15, number(Material.EXPERIENCE_BOTTLE, "§dXP za blok", String.valueOf(c.getInt(path + "xp"))));
        inv.setItem(20, number(Material.RABBIT_FOOT, "§6Szansa na x2", c.getInt(path + "szansa_x2") + "%"));
        inv.setItem(22, onOff("Generator włączony", c.getBoolean(path + "wlaczony")));
        inv.setItem(23, onOff("Wymaga permisji", c.getBoolean(path + "wymaga_permisji")));
        inv.setItem(24, onOff("Cząsteczki", c.getBoolean(path + "czasteczki")));
        inv.setItem(36, item(Material.ARROW, "§7Powrót"));
        inv.setItem(40, item(Material.BLAZE_ROD, "§6§lWeź różdżkę"));
        inv.setItem(44, item(Material.TNT, "§c§lUsuń generator", "§7Shift + PPM (usuwa też postawione)"));
    }

    private static ItemStack number(Material m, String name, String value) {
        return item(m, name, "§7Wartość: §f" + value, "§eLPM §7+1  §ePPM §7-1", "§eShift §7= o 10");
    }

    private static ItemStack onOff(String name, boolean on) {
        return item(on ? Material.LIME_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE,
                (on ? "§a" : "§c") + name, on ? "§a✔ TAK" : "§c✘ NIE", "§7Kliknij, aby zmienić");
    }

    void openSettings(Player p) {
        Holder h = create("gracz", null, 27, "§2§lTwoje ustawienia");
        drawSettings(h, p);
        p.openInventory(h.inventory);
    }

    private void drawSettings(Holder h, Player p) {
        h.inventory.setItem(10, onOff("Sprzedawanie bloków", plugin.flag(p, "sprzedaz", true)));
        h.inventory.setItem(11, onOff("Bloki prosto do ekwipunku", plugin.flag(p, "do_eq", true)));
        h.inventory.setItem(12, onOff("Wiadomości o zarobku", plugin.flag(p, "wiadomosci", true)));
        h.inventory.setItem(13, onOff("Dźwięki", plugin.flag(p, "dzwieki", true)));
        h.inventory.setItem(16, item(Material.PLAYER_HEAD, "§e§lTwoje statystyki",
                "§7Wykopane: §f" + (long) plugin.number(p, "wykopane"),
                "§7Zarobione: §a" + String.format(Locale.US, "%.2f", plugin.number(p, "zarobione")) + "$"));
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Holder h)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() == null) return;
        if (!e.isLeftClick() && !e.isRightClick()) return;
        boolean top = e.getClickedInventory() == e.getView().getTopInventory();
        int slot = e.getSlot();

        if (h.kind.equals("gracz")) {
            if (!top) return;
            String[] flags = {"sprzedaz", "do_eq", "wiadomosci", "dzwieki"};
            if (slot >= 10 && slot <= 13) {
                plugin.toggleFlag(p, flags[slot - 10], true);
                plugin.saveData();
                drawSettings(h, p);
            }
            return;
        }
        if (!p.hasPermission("ageneratory.admin")) return;

        if (h.kind.equals("lista")) {
            if (!top) return;
            if (slot == 49) {
                int n = 1;
                while (plugin.getTypes().contains("gen" + n)) n++;
                String id = "gen" + n;
                plugin.createType(id);
                later(() -> openEdit(p, id));
            } else if (slot < h.types.size()) {
                String type = h.types.get(slot);
                if (!plugin.getTypes().contains(type)) return;
                if (e.isRightClick()) plugin.generators.giveWand(p, type);
                else later(() -> openEdit(p, type));
            }
            return;
        }

        if (!plugin.getTypes().contains(h.type)) return;
        String path = "typy." + h.type + ".";
        if (!top) {
            ItemStack clicked = e.getCurrentItem();
            if (clicked == null) return;
            Material m = clicked.getType();
            if (!m.isBlock() || !m.isSolid() || m.hasGravity() || m == Material.BEDROCK) {
                p.sendMessage("§cWybierz zwykły, pełny blok (bez piasku i bedrocka).");
                return;
            }
            plugin.getConfig().set(path + "blok", m.name());
        } else {
            int step = (e.isRightClick() ? -1 : 1) * (e.isShiftClick() ? 10 : 1);
            switch (slot) {
                case 11 -> add(path + "czas", step, 1, 3600);
                case 13 -> add(path + "kasa", step, 0, 1000000);
                case 15 -> add(path + "xp", step, 0, 1000);
                case 20 -> add(path + "szansa_x2", step, 0, 100);
                case 22 -> flip(path + "wlaczony");
                case 23 -> flip(path + "wymaga_permisji");
                case 24 -> flip(path + "czasteczki");
                case 36 -> { later(() -> openList(p)); return; }
                case 40 -> { plugin.generators.giveWand(p, h.type); return; }
                case 44 -> {
                    if (!e.isRightClick() || !e.isShiftClick()) return;
                    plugin.generators.removeType(h.type);
                    plugin.getConfig().set("typy." + h.type, null);
                    plugin.saveConfig();
                    later(() -> openList(p));
                    return;
                }
                default -> { return; }
            }
        }
        plugin.saveConfig();
        plugin.generators.refreshAll();
        drawEdit(h);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Holder) e.setCancelled(true);
    }

    private void later(Runnable r) {
        Bukkit.getScheduler().runTask(plugin, r);
    }

    private void flip(String path) {
        plugin.getConfig().set(path, !plugin.getConfig().getBoolean(path));
    }

    private void add(String path, int step, int min, int max) {
        plugin.getConfig().set(path, Math.max(min, Math.min(max, plugin.getConfig().getInt(path) + step)));
    }
}
