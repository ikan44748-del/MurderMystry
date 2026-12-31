package my.voidmm.game;

import java.util.*;
import my.voidmm.Items;
import my.voidmm.Msg;
import my.voidmm.VoidMurderMystery;
import org.bukkit.*;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class Gold {
    private final VoidMurderMystery plugin;
    private final GameManager game;
    private final List<Item> active = new ArrayList<>();
    private final Random random = new Random();

    Gold(VoidMurderMystery plugin, GameManager game) {
        this.plugin = plugin;
        this.game = game;
    }

    public void spawn(int amount) {
        List<Location> nodes = plugin.maps().points("arena.gold");
        Collections.shuffle(nodes, random);
        for (Location node : nodes) {
            if (amount <= 0 || active.size() >= 30) return;
            if (active.stream().anyMatch(i -> i.getWorld().equals(node.getWorld()) && i.getLocation().distanceSquared(node) < 2)) continue;
            Material m = random.nextBoolean() ? Material.GOLD_INGOT : Material.AMETHYST_SHARD;
            Item item = node.getWorld().dropItem(node, Items.of(m, "gold", "&6Emas Void"));
            item.setVelocity(new org.bukkit.util.Vector());
            item.setGlowing(true);
            item.setPersistent(false);
            item.setUnlimitedLifetime(true);
            item.setCanMobPickup(false);
            item.addScoreboardTag(Combat.TAG);
            active.add(item);
            amount--;
        }
    }

    public void pickup(Player p, Item item) {
        PlayerData d = game.data(p);
        if (game.state() != GameManager.State.PLAYING || d == null || !d.alive) return;
        d.gold += item.getItemStack().getAmount();
        active.remove(item);
        item.remove();
        p.playSound(p, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.4f);
        Msg.bar(p, "&6+1 Emas Void &7(" + d.gold + "/10)");
        reward(p, d);
        game.hud.update();
    }

    private void reward(Player p, PlayerData d) {
        if (d.gold < 10 || (d.role != Role.INNOCENT && d.role != Role.MEDIC)) return;
        for (ItemStack it : p.getInventory().getContents()) {
            if (Items.id(it).equals("emergency")) return;
        }
        d.gold -= 10;
        p.getInventory().addItem(Items.emergencyBow());
        p.getInventory().setItem(9, Items.arrow());
        Msg.title(p, "&e&lBUSUR KECEMASAN", "&7Satu panah. Jangan sia-siakan.");
    }

    void tick(int ticks) {
        if (game.state() == GameManager.State.PLAYING && ticks % 160 == 0) spawn(4);
        active.removeIf(i -> !i.isValid() && i.isDead());
    }

    void clear() {
        active.forEach(Item::remove);
        active.clear();
    }
}
