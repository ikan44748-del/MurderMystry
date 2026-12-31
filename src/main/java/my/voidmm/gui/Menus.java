package my.voidmm.gui;

import java.util.Random;
import my.voidmm.Items;
import my.voidmm.Msg;
import my.voidmm.VoidMurderMystery;
import my.voidmm.game.GameManager;
import my.voidmm.game.PlayerData;
import my.voidmm.game.Role;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public final class Menus {
    public enum Type { ADMIN, ROLES, SHOP }

    public static final class Holder implements InventoryHolder {
        public final Type type;
        private Inventory inv;
        Holder(Type type) { this.type = type; }
        @Override public Inventory getInventory() { return inv; }
    }

    private final VoidMurderMystery plugin;

    public Menus(VoidMurderMystery plugin) { this.plugin = plugin; }

    private Inventory create(Type type, int size, String title) {
        Holder h = new Holder(type);
        h.inv = Bukkit.createInventory(h, size, Msg.c(title));
        Material[] panes = {Material.MAGENTA_STAINED_GLASS_PANE, Material.PURPLE_STAINED_GLASS_PANE, Material.BLACK_STAINED_GLASS_PANE};
        for (int i = 0; i < size; i++) {
            if (i < 9 || i >= size - 9 || i % 9 == 0 || i % 9 == 8) h.inv.setItem(i, Items.of(panes[i % 3], "pane", " "));
        }
        return h.inv;
    }

    private void button(Inventory inv, int slot, Material m, String name, String... lore) {
        inv.setItem(slot, Items.of(m, "button", name, lore));
    }

    public void admin(Player p) {
        Inventory i = create(Type.ADMIN, 45, "&5&lPanel Pentadbir Void");
        int minutes = plugin.getConfig().getInt("settings.duration-minutes", 5);
        button(i, 10, Material.EMERALD_BLOCK, "&a&lMula Perlawanan");
        button(i, 11, Material.REDSTONE_BLOCK, "&c&lTamat Perlawanan");
        button(i, 13, Material.END_CRYSTAL, "&d&lBina Peta Kota The End (120x120)", "&7Dibina di kedudukan anda.");
        button(i, 14, Material.BARRIER, "&4&lPadam Peta (Undo)");
        button(i, 16, Material.PLAYER_HEAD, "&6&lTetapan Bilangan Peranan");
        button(i, 19, Material.LEVER, "&e&lMod Ujian Admin (1v1 / Solo)", "&7Status: " + (plugin.game().testMode() ? "&aAKTIF" : "&cMATI"));
        button(i, 21, Material.IRON_SWORD, "&c&lTukar Role Ujian");
        button(i, 23, Material.GOLD_INGOT, "&e&lSpawn Emas Void Sekarang");
        button(i, 25, Material.CLOCK, "&b&lUbah Masa Perlawanan", "&7Semasa: &f" + minutes + " minit");
        button(i, 28, Material.BELL, "&6&lAktifkan Saat Genting (60s)");
        button(i, 40, Material.COMPASS, "&f&lSet Lobi Utama", "&7Guna kedudukan anda sekarang.");
        p.openInventory(i);
    }

    private void roles(Player p) {
        Inventory i = create(Type.ROLES, 27, "&6&lBilangan Peranan");
        var c = plugin.getConfig();
        button(i, 11, Material.IRON_SWORD, "&cPembunuh: &f" + c.getInt("settings.murderers"), "&7Klik untuk tukar 1 / 2");
        button(i, 13, Material.BOW, "&9Detektif: &f" + c.getInt("settings.detectives"), "&7Klik untuk tukar 1 / 2");
        button(i, 15, Material.BLAZE_ROD, "&bTabib: " + (c.getBoolean("settings.medic") ? "&aON" : "&cOFF"));
        button(i, 22, Material.ARROW, "&7Kembali");
        p.openInventory(i);
    }

    public void shop(Player p) {
        PlayerData d = plugin.game().data(p);
        if (plugin.game().state() != GameManager.State.PLAYING || d == null || !d.alive) return;
        Inventory i = create(Type.SHOP, 27, "&d&lKedai Taktikal &8(Emas: " + d.gold + ")");
        if (d.role == Role.MURDERER) {
            button(i, 11, Material.ENDER_EYE, "&5Langkah Bayang", "&7Halimunan + Laju II (5s)", "&66 Emas");
            button(i, 15, Material.GUNPOWDER, "&8Bom Asap", "&7Tabir asap untuk melarikan diri", "&64 Emas");
        } else {
            button(i, 10, Material.POTION, "&7Posyen Halimunan", "&7Halimunan 6s", "&65 Emas");
            button(i, 12, Material.COMPASS, "&bKompas Jejak", "&7Menjejak selama 8s", "&64 Emas");
            button(i, 14, Material.COBWEB, "&fPerangkap Jaring", "&7Jaring di kaki anda, 10s", "&66 Emas");
            button(i, 16, Material.GOLDEN_APPLE, "&6Perisai Nyawa", "&72 jantung emas (tidak menahan pisau)", "&68 Emas");
        }
        p.openInventory(i);
    }

    public void click(Player p, Type type, int slot) {
        GameManager game = plugin.game();
        var c = plugin.getConfig();
        if (type == Type.SHOP) { buy(p, slot); return; }
        if (!p.hasPermission("voidmm.admin")) return;
        if (type == Type.ROLES) {
            if (slot == 11) c.set("settings.murderers", c.getInt("settings.murderers") == 1 ? 2 : 1);
            else if (slot == 13) c.set("settings.detectives", c.getInt("settings.detectives") == 1 ? 2 : 1);
            else if (slot == 15) c.set("settings.medic", !c.getBoolean("settings.medic"));
            else if (slot == 22) { admin(p); return; }
            else return;
            plugin.saveConfig();
            roles(p);
            return;
        }
        switch (slot) {
            case 10 -> { p.closeInventory(); game.start(p); }
            case 11 -> { p.closeInventory(); game.end("&c&lTAMAT", "&7Dihentikan oleh pentadbir."); }
            case 13 -> { p.closeInventory(); plugin.maps().build(p); }
            case 14 -> { p.closeInventory(); plugin.maps().undo(p); }
            case 16 -> roles(p);
            case 19 -> { game.toggleTestMode(); admin(p); }
            case 21 -> { p.closeInventory(); game.cycleRole(p); }
            case 23 -> { if (game.running()) game.gold.spawn(15); else Msg.send(p, "&cMulakan perlawanan dahulu."); }
            case 25 -> {
                int m = c.getInt("settings.duration-minutes", 5);
                c.set("settings.duration-minutes", m == 3 ? 5 : m == 5 ? 8 : 3);
                plugin.saveConfig();
                admin(p);
            }
            case 28 -> { p.closeInventory(); game.triggerEndgame(); }
            case 40 -> { plugin.maps().setLobby(p.getLocation()); Msg.send(p, "&aLobi disimpan."); }
            default -> { }
        }
    }

    private boolean pay(Player p, PlayerData d, int cost) {
        if (d.gold < cost) {
            Msg.bar(p, "&cEmas Void tidak mencukupi!");
            return false;
        }
        d.gold -= cost;
        p.playSound(p, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1f);
        p.closeInventory();
        return true;
    }

    private void effect(Player p, PotionEffectType type, int ticks, int amp) {
        p.addPotionEffect(new PotionEffect(type, ticks, amp, false, false));
    }

    private void buy(Player p, int slot) {
        GameManager game = plugin.game();
        PlayerData d = game.data(p);
        if (game.state() != GameManager.State.PLAYING || d == null || !d.alive) return;
        if (d.role == Role.MURDERER) {
            if (slot == 11 && pay(p, d, 6)) {
                effect(p, PotionEffectType.INVISIBILITY, 100, 0);
                effect(p, PotionEffectType.SPEED, 100, 1);
            } else if (slot == 15 && pay(p, d, 4)) {
                smoke(p.getLocation().add(0, 1, 0));
            }
            return;
        }
        if (slot == 10 && pay(p, d, 5)) {
            effect(p, PotionEffectType.INVISIBILITY, 120, 0);
        } else if (slot == 12 && pay(p, d, 4)) {
            d.compassUntil = System.currentTimeMillis() + 8000;
            p.getInventory().addItem(Items.of(Material.COMPASS, "compass", "&bKompas Jejak"));
        } else if (slot == 14 && p.getLocation().getBlock().getType().isAir() && pay(p, d, 6)) {
            game.placeTrap(p.getLocation());
        } else if (slot == 16 && pay(p, d, 8)) {
            effect(p, PotionEffectType.ABSORPTION, 600, 0);
        }
    }

    private void smoke(Location at) {
        Random r = new Random();
        at.getWorld().playSound(at, Sound.ENTITY_GENERIC_EXTINGUISH_FIRE, 1.5f, 0.7f);
        for (int t = 0; t < 100; t += 5) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                for (int n = 0; n < 25; n++) {
                    at.getWorld().spawnParticle(Particle.CAMPFIRE_COSY_SMOKE,
                            at.clone().add(r.nextGaussian() * 1.5, r.nextDouble() * 2 - 1, r.nextGaussian() * 1.5), 0, 0, 0.01, 0, 1);
                }
            }, t);
        }
        for (Player o : plugin.game().alivePlayers()) {
            if (plugin.game().data(o).role != Role.MURDERER && o.getWorld().equals(at.getWorld())
                    && o.getLocation().distanceSquared(at) < 25) effect(o, PotionEffectType.BLINDNESS, 50, 0);
        }
    }
}
