package my.voidmm.game;

import java.util.*;
import my.voidmm.Items;
import my.voidmm.Msg;
import my.voidmm.VoidMurderMystery;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.CompassMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.EulerAngle;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

/** Knife, bow, shield, dropped bow, corpses and compasses. */
public final class Combat {
    public static final String TAG = "vmm_game", DUMMY = "vmm_dummy";

    private static final class Thrown {
        UUID owner;
        ArmorStand stand;
        Vector dir;
        double travelled;
        boolean returning;
    }

    private final VoidMurderMystery plugin;
    private final GameManager game;
    private final List<Thrown> knives = new ArrayList<>();
    private final List<ArmorStand> bows = new ArrayList<>(), corpses = new ArrayList<>(), dummies = new ArrayList<>();

    Combat(VoidMurderMystery plugin, GameManager game) {
        this.plugin = plugin;
        this.game = game;
    }

    public boolean bowDropped() { return !bows.isEmpty(); }

    private ArmorStand stand(Location at) {
        return at.getWorld().spawn(at, ArmorStand.class, a -> {
            a.setInvisible(true);
            a.setMarker(true);
            a.setGravity(false);
            a.setPersistent(false);
            a.addScoreboardTag(TAG);
        });
    }

    // ---------- killing ----------
    /** A murderer's blade reaches a victim; a medic shield absorbs it once. */
    public void stab(Player killer, Player victim) {
        PlayerData k = game.data(killer), v = game.data(victim);
        if (game.state() != GameManager.State.PLAYING || k == null || v == null || !k.alive || !v.alive) return;
        if (k.role != Role.MURDERER || v.role == Role.MURDERER) return;
        long now = System.currentTimeMillis();
        if (now < v.invulnerableUntil) return;
        if (v.shielded) {
            v.shielded = false;
            v.invulnerableUntil = now + 1500;
            victim.getWorld().playSound(victim.getLocation(), Sound.ITEM_SHIELD_BREAK, 2f, 0.8f);
            victim.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 60, 1));
            Msg.title(victim, "&6&lPERISAI PECAH!", "&eLARI!");
            return;
        }
        game.eliminate(victim, "Ditikam dalam kegelapan");
    }

    public void shield(Player medic, Player target) {
        PlayerData m = game.data(medic), t = game.data(target);
        if (game.state() != GameManager.State.PLAYING || m == null || t == null || !m.alive || !t.alive) return;
        if (m.role != Role.MEDIC || m.medicUsed) return;
        m.medicUsed = true;
        t.shielded = true;
        medic.getInventory().setItemInMainHand(null);
        Msg.send(medic, "&bPerisai emas kini melindungi &f" + target.getName() + "&b.");
        Msg.bar(target, "&6Satu perisai emas melindungi anda...");
        target.playSound(target, Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.5f);
    }

    public void arrowHit(Player shooter, Player victim) {
        PlayerData s = game.data(shooter), v = game.data(victim);
        if (game.state() != GameManager.State.PLAYING || s == null || v == null || !v.alive || s == v) return;
        if (v.role == Role.MURDERER) {
            game.eliminate(victim, "Ditembak Busur Keadilan");
        } else if (s.role != Role.MURDERER) {
            game.broadcast("&cPanah tersasar! Darah yang suci telah tumpah...");
            game.eliminate(victim, "Terkena panah tersasar");
            if (game.running() && s.alive) game.eliminate(shooter, "Anda membunuh yang tidak bersalah");
        }
    }

    // ---------- knife throw ----------
    public void throwKnife(Player p) {
        PlayerData d = game.data(p);
        long now = System.currentTimeMillis();
        if (game.state() != GameManager.State.PLAYING || d == null || !d.alive || d.role != Role.MURDERER) return;
        if (now < d.knifeReadyAt || !Items.id(p.getInventory().getItemInMainHand()).equals("knife")) return;
        d.knifeReadyAt = now + 10_000;
        p.getInventory().setItemInMainHand(null);
        Thrown t = new Thrown();
        t.owner = d.id;
        t.dir = p.getEyeLocation().getDirection().normalize();
        t.stand = stand(p.getEyeLocation().subtract(0, 1.2, 0));
        t.stand.setArms(true);
        t.stand.getEquipment().setItem(EquipmentSlot.HAND, Items.knife());
        knives.add(t);
        p.playSound(p, Sound.ITEM_TRIDENT_THROW, 1f, 1.3f);
    }

    private void moveKnives(int ticks) {
        for (Thrown t : new ArrayList<>(knives)) {
            if (!knives.contains(t)) continue; // match ended mid-loop
            Player owner = Bukkit.getPlayer(t.owner);
            PlayerData d = owner == null ? null : game.data(owner);
            if (d == null || !d.alive || d.role != Role.MURDERER) { remove(t); continue; }
            Location at = t.stand.getLocation().add(0, 1.2, 0);
            if (t.returning) {
                Vector back = owner.getEyeLocation().toVector().subtract(at.toVector());
                if (back.length() < 2 || (t.travelled += 2) > 80) {
                    remove(t);
                    owner.getInventory().addItem(Items.knife());
                    owner.setCooldown(Material.IRON_SWORD, (int) Math.max(0, (d.knifeReadyAt - System.currentTimeMillis()) / 50));
                } else {
                    t.stand.teleport(t.stand.getLocation().add(back.normalize().multiply(2)));
                }
                continue;
            }
            RayTraceResult wall = at.getWorld().rayTraceBlocks(at, t.dir, 1.0, FluidCollisionMode.NEVER, true);
            double step = wall == null ? 1.0 : at.toVector().distance(wall.getHitPosition());
            for (Player v : game.alivePlayers()) {
                if (v != owner && v.getBoundingBox().expand(0.4).rayTrace(at.toVector(), t.dir, step) != null) stab(owner, v);
            }
            for (ArmorStand dummy : new ArrayList<>(dummies)) {
                if (dummy.getBoundingBox().expand(0.4).rayTrace(at.toVector(), t.dir, step) != null) hitDummy(dummy);
            }
            if (!knives.contains(t)) continue;
            t.travelled += step;
            if (wall != null || t.travelled >= 20) {
                t.returning = true;
                t.travelled = 0;
                continue;
            }
            t.stand.teleport(t.stand.getLocation().add(t.dir.clone().multiply(step)));
            t.stand.setRightArmPose(new EulerAngle(ticks * 0.9, 0, 0));
            at.getWorld().spawnParticle(Particle.CRIT, at, 2, 0.05, 0.05, 0.05, 0);
        }
    }

    private void remove(Thrown t) {
        t.stand.remove();
        knives.remove(t);
    }

    // ---------- test dummy ----------
    public void spawnDummy(Location at) {
        ArmorStand a = at.getWorld().spawn(at, ArmorStand.class, s -> {
            s.setPersistent(false);
            s.addScoreboardTag(TAG);
            s.addScoreboardTag(DUMMY);
            s.setCustomName(Msg.c("&eSasaran Ujian"));
            s.setCustomNameVisible(true);
        });
        dummies.add(a);
    }

    public void hitDummy(ArmorStand a) {
        if (!dummies.remove(a)) return;
        a.getWorld().playSound(a.getLocation(), Sound.ENTITY_ARMOR_STAND_BREAK, 1f, 1f);
        a.getWorld().spawnParticle(Particle.CRIT, a.getLocation().add(0, 1, 0), 30);
        a.remove();
    }

    // ---------- dropped bow ----------
    public void dropBow(Location at) {
        Location l = at.clone();
        for (int i = 0; i < 24 && l.getBlock().getRelative(0, -1, 0).isPassable(); i++) l.subtract(0, 1, 0);
        if (l.getBlock().getRelative(0, -1, 0).isPassable() || plugin.maps().fellOut(l)) {
            List<Location> s = plugin.maps().points("arena.spawns");
            l = s.get(new Random().nextInt(s.size()));
        }
        ArmorStand a = stand(l);
        a.getEquipment().setHelmet(new ItemStack(Material.BOW));
        bows.add(a);
        game.broadcast("&6&lBusur Detektif telah terjatuh! Cepat kutip!");
    }

    private void checkBows(int ticks) {
        for (ArmorStand a : new ArrayList<>(bows)) {
            Location l = a.getLocation();
            if (ticks % 4 == 0) {
                for (double y = 0; y < 4; y += 0.4) {
                    l.getWorld().spawnParticle(Particle.DUST, l.clone().add(0, y, 0), 2, 0.15, 0.1, 0.15,
                            new Particle.DustOptions(Color.fromRGB(255, 200, 40), 1.4f));
                }
            }
            for (Player p : game.alivePlayers()) {
                PlayerData d = game.data(p);
                if (ticks % 40 == 0) Msg.bar(p, "&6Busur Detektif telah terjatuh! Cepat kutip!");
                if (d.role != Role.INNOCENT && d.role != Role.MEDIC) continue;
                if (!p.getWorld().equals(l.getWorld()) || p.getLocation().distanceSquared(l) > 1.7) continue;
                d.role = Role.DETECTIVE;
                for (ItemStack it : p.getInventory().getContents()) {
                    if (Items.id(it).equals("emergency") || Items.id(it).equals("medic")) p.getInventory().remove(it);
                }
                p.getInventory().addItem(Items.justiceBow());
                if (!p.getInventory().contains(Material.ARROW)) p.getInventory().setItem(9, Items.arrow());
                Msg.title(p, "&6&lWIRA BAHARU", "&eAnda kini Detektif Diraja!");
                game.broadcast("&eSeorang wira telah mengangkat Busur Keadilan...");
                a.remove();
                bows.remove(a);
                break;
            }
        }
    }

    // ---------- corpses ----------
    void corpse(Player victim) {
        Location base = victim.getLocation();
        ArmorStand a = stand(base.clone().subtract(0, 1.35, 0));
        ItemStack skull = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) skull.getItemMeta();
        meta.setOwningPlayer(victim);
        skull.setItemMeta(meta);
        a.getEquipment().setHelmet(skull);
        a.getEquipment().setChestplate(new ItemStack(Material.LEATHER_CHESTPLATE));
        a.setHeadPose(new EulerAngle(Math.toRadians(-80), 0, Math.toRadians(15)));
        a.setBodyPose(new EulerAngle(Math.toRadians(90), 0, 0));
        corpses.add(a);
    }

    // ---------- compasses ----------
    void updateCompass(Player p) {
        PlayerData d = game.data(p);
        long now = System.currentTimeMillis();
        for (int slot = 0; slot < 36; slot++) {
            ItemStack it = p.getInventory().getItem(slot);
            String id = Items.id(it);
            if (!id.equals("tracker") && !id.equals("compass")) continue;
            if (id.equals("compass") && now > d.compassUntil) {
                p.getInventory().setItem(slot, null);
                continue;
            }
            Location target = null;
            if (id.equals("compass") && !bows.isEmpty()) {
                target = bows.get(0).getLocation();
            } else {
                double best = Double.MAX_VALUE;
                for (Player o : game.alivePlayers()) {
                    if (o == p || !o.getWorld().equals(p.getWorld())) continue;
                    if (d.role == Role.MURDERER && game.data(o).role == Role.MURDERER) continue;
                    double dist = o.getLocation().distanceSquared(p.getLocation());
                    if (dist < best) { best = dist; target = o.getLocation(); }
                }
            }
            if (target == null) continue;
            CompassMeta meta = (CompassMeta) it.getItemMeta();
            meta.setLodestoneTracked(false);
            meta.setLodestone(target);
            it.setItemMeta(meta);
            p.getInventory().setItem(slot, it);
        }
    }

    void tick(int ticks) {
        moveKnives(ticks);
        checkBows(ticks);
        if (ticks % 10 != 0) return;
        for (ArmorStand a : corpses) {
            Location l = a.getLocation().add(0, 1.5, 0);
            l.getWorld().spawnParticle(Particle.BLOCK, l, 8, 0.4, 0.1, 0.4, Material.REDSTONE_BLOCK.createBlockData());
        }
        // golden shield shimmer, visible only to the protected player
        for (Player p : game.alivePlayers()) {
            if (game.data(p).shielded) p.spawnParticle(Particle.WAX_ON, p.getLocation().add(0, 1, 0), 4, 0.5, 0.6, 0.5, 0);
        }
    }

    void clear() {
        knives.forEach(t -> t.stand.remove());
        knives.clear();
        for (List<ArmorStand> list : List.of(bows, corpses, dummies)) {
            list.forEach(Entity::remove);
            list.clear();
        }
    }
}
