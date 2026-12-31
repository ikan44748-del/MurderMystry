package my.voidmm.listener;

import io.papermc.paper.event.player.AsyncChatEvent;
import my.voidmm.Items;
import my.voidmm.Msg;
import my.voidmm.VoidMurderMystery;
import my.voidmm.game.*;
import my.voidmm.gui.Menus;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.hanging.HangingBreakEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;

public final class GameListener implements Listener {
    private static final NamespacedKey SHOT = new NamespacedKey("voidmm", "shot");
    private final VoidMurderMystery plugin;

    public GameListener(VoidMurderMystery plugin) { this.plugin = plugin; }

    private GameManager game() { return plugin.game(); }
    private boolean playing(Entity e) { return e instanceof Player p && game().data(p) != null; }
    private boolean guarded(Player p, Location l) {
        return playing(p) || (plugin.maps().inArena(l) && !(p.hasPermission("voidmm.admin") && p.getGameMode() == GameMode.CREATIVE));
    }

    // ---------- combat ----------
    @EventHandler(priority = EventPriority.HIGH)
    public void onDamage(EntityDamageEvent e) {
        if (e.getEntity().getScoreboardTags().contains("vmm_map")) { e.setCancelled(true); return; }
        if (e instanceof EntityDamageByEntityEvent by) {
            Entity source = by.getDamager();
            if (e.getEntity() instanceof ArmorStand a && a.getScoreboardTags().contains(Combat.DUMMY)) {
                e.setCancelled(true);
                if (source instanceof Arrow || (source instanceof Player p && Items.id(p.getInventory().getItemInMainHand()).equals("knife"))) {
                    game().combat.hitDummy(a);
                    if (source instanceof Arrow) source.remove();
                }
                return;
            }
            if (e.getEntity() instanceof Player victim && playing(victim)) {
                e.setCancelled(true);
                if (source instanceof Arrow arrow && arrow.getShooter() instanceof Player shooter
                        && arrow.getPersistentDataContainer().has(SHOT, PersistentDataType.BYTE)) {
                    arrow.remove();
                    game().combat.arrowHit(shooter, victim);
                } else if (source instanceof Player killer && by.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK
                        && Items.id(killer.getInventory().getItemInMainHand()).equals("knife")) {
                    game().combat.stab(killer, victim);
                }
                return;
            }
            if (playing(source)) e.setCancelled(true);
            return;
        }
        // environment: harmless during grace, lethal damage becomes elimination
        if (e.getEntity() instanceof Player p && playing(p)) {
            if (game().state() != GameManager.State.PLAYING) e.setCancelled(true);
            else if (e.getFinalDamage() >= p.getHealth()) {
                e.setCancelled(true);
                game().eliminate(p, "Ditelan bahaya Void");
            }
        }
    }

    @EventHandler
    public void onShoot(EntityShootBowEvent e) {
        if (!(e.getEntity() instanceof Player p) || !playing(p)) return;
        PlayerData d = game().data(p);
        String id = Items.id(e.getBow());
        long now = System.currentTimeMillis();
        boolean justice = id.equals("justice");
        if (game().state() != GameManager.State.PLAYING || d.role == Role.MURDERER || (justice && now < d.bowReadyAt)) {
            e.setCancelled(true);
            p.updateInventory();
            return;
        }
        e.getProjectile().getPersistentDataContainer().set(SHOT, PersistentDataType.BYTE, (byte) 1);
        if (e.getProjectile() instanceof AbstractArrow a) a.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
        if (justice) {
            d.bowReadyAt = now + 3500;
            p.setCooldown(Material.BOW, 70);
        } else if (id.equals("emergency")) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                for (var it : p.getInventory().getContents()) {
                    if (Items.id(it).equals("emergency")) p.getInventory().remove(it);
                }
            });
        }
    }

    @EventHandler
    public void onArrowLand(ProjectileHitEvent e) {
        if (e.getHitBlock() != null && e.getEntity().getPersistentDataContainer().has(SHOT, PersistentDataType.BYTE)) {
            e.getEntity().remove();
        }
    }

    // ---------- interaction ----------
    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        Block b = e.getClickedBlock();
        boolean right = e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK;
        if (playing(p) && right) {
            String id = Items.id(e.getItem());
            if (id.equals("shop")) { e.setCancelled(true); plugin.menus().shop(p); return; }
            if (id.equals("knife") && e.getHand() == EquipmentSlot.HAND) { e.setCancelled(true); game().combat.throwKnife(p); return; }
        }
        if (b == null || !guarded(p, b.getLocation())) return;
        // only trapdoors stay usable; beds, containers, lecterns and beacons are locked
        if (!(right && b.getType().name().endsWith("TRAPDOOR"))) {
            e.setUseInteractedBlock(Event.Result.DENY);
            if (e.getAction() == Action.PHYSICAL) e.setCancelled(true);
        }
    }

    @EventHandler
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        Player p = e.getPlayer();
        Entity t = e.getRightClicked();
        if (t.getScoreboardTags().contains("vmm_secret")) {
            e.setCancelled(true);
            Location to = plugin.maps().point("arena.secret");
            if (to != null) {
                p.teleport(to);
                p.playSound(p, Sound.BLOCK_PISTON_EXTEND, 1f, 0.6f);
                Msg.bar(p, "&8Laluan rahsia terbuka...");
            }
            return;
        }
        if (t.getScoreboardTags().contains("vmm_map")) e.setCancelled(true);
        if (e.getHand() == EquipmentSlot.HAND && t instanceof Player target
                && Items.id(p.getInventory().getItemInMainHand()).equals("medic")) {
            game().combat.shield(p, target);
        }
    }

    @EventHandler
    public void onStand(PlayerArmorStandManipulateEvent e) {
        var tags = e.getRightClicked().getScoreboardTags();
        if (tags.contains("vmm_map") || tags.contains(Combat.TAG)) e.setCancelled(true);
    }

    @EventHandler
    public void onHanging(HangingBreakEvent e) {
        if (e.getEntity().getScoreboardTags().contains("vmm_map")) e.setCancelled(true);
    }

    @EventHandler
    public void onPickup(EntityPickupItemEvent e) {
        if (Items.id(e.getItem().getItemStack()).equals("gold")) {
            e.setCancelled(true);
            if (e.getEntity() instanceof Player p) game().gold.pickup(p, e.getItem());
        } else if (playing(e.getEntity())) {
            e.setCancelled(true);
        }
    }

    // ---------- protection ----------
    @EventHandler
    public void onBreak(BlockBreakEvent e) {
        if (guarded(e.getPlayer(), e.getBlock().getLocation())) e.setCancelled(true);
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent e) {
        if (guarded(e.getPlayer(), e.getBlock().getLocation())) e.setCancelled(true);
    }

    @EventHandler public void onDrop(PlayerDropItemEvent e) { if (playing(e.getPlayer())) e.setCancelled(true); }
    @EventHandler public void onSwap(PlayerSwapHandItemsEvent e) { if (playing(e.getPlayer())) e.setCancelled(true); }
    @EventHandler public void onFood(FoodLevelChangeEvent e) { if (playing(e.getEntity())) e.setCancelled(true); }

    @EventHandler
    public void onPhysics(BlockPhysicsEvent e) {
        String n = e.getBlock().getType().name();
        if ((n.startsWith("CHORUS") || n.startsWith("CAVE_VINES") || n.endsWith("ROOTS")) && plugin.maps().inArena(e.getBlock().getLocation())) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onGrow(BlockGrowEvent e) {
        if (plugin.maps().inArena(e.getBlock().getLocation())) e.setCancelled(true);
    }

    @EventHandler
    public void onSpread(BlockSpreadEvent e) {
        if (plugin.maps().inArena(e.getBlock().getLocation())) e.setCancelled(true);
    }

    @EventHandler
    public void onExplode(EntityExplodeEvent e) {
        if (plugin.maps().inArena(e.getLocation())) e.blockList().clear();
    }

    // ---------- menus ----------
    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getView().getTopInventory().getHolder() instanceof Menus.Holder h) {
            e.setCancelled(true);
            if (e.getRawSlot() >= 0 && e.getRawSlot() < e.getView().getTopInventory().getSize()) {
                plugin.menus().click(p, h.type, e.getRawSlot());
            }
        } else if (playing(p)) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menus.Holder || playing(e.getWhoClicked())) e.setCancelled(true);
    }

    // ---------- chat & connection ----------
    @EventHandler(ignoreCancelled = true)
    public void onChat(AsyncChatEvent e) {
        if (game().dead.contains(e.getPlayer().getUniqueId())) {
            e.viewers().removeIf(v -> v instanceof Player p && !game().dead.contains(p.getUniqueId()));
            e.renderer((source, name, message, viewer) -> Msg.comp("&8[Roh] &7").append(name).append(Msg.comp("&8: &7")).append(message));
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { game().quit(e.getPlayer()); }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) { game().restore(e.getPlayer()); } // crash recovery
}
