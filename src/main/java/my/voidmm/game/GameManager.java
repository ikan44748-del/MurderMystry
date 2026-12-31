package my.voidmm.game;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import my.voidmm.Items;
import my.voidmm.Msg;
import my.voidmm.VoidMurderMystery;
import org.bukkit.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

public final class GameManager {
    public enum State { LOBBY, GRACE, PLAYING }

    private final VoidMurderMystery plugin;
    public final Map<UUID, PlayerData> players = new LinkedHashMap<>();
    public final Set<UUID> dead = ConcurrentHashMap.newKeySet();
    public final Set<UUID> queue = new LinkedHashSet<>();
    private final Map<Location, BlockData> tempBlocks = new HashMap<>();
    private final Random random = new Random();

    private State state = State.LOBBY;
    private boolean testMode, endgame;
    private int ticks, graceLeft, timeLeft, autoStart = -1;

    public final Hud hud;
    public final Combat combat;
    public final Gold gold;

    public GameManager(VoidMurderMystery plugin) {
        this.plugin = plugin;
        hud = new Hud(this);
        combat = new Combat(plugin, this);
        gold = new Gold(plugin, this);
        new BukkitRunnable() {
            @Override public void run() { tick(); }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    // ---------- queries ----------
    public State state() { return state; }
    public boolean running() { return state != State.LOBBY; }
    public boolean testMode() { return testMode; }
    public void toggleTestMode() { testMode = !testMode; }
    public int timeLeft() { return timeLeft; }
    public PlayerData data(Player p) { return players.get(p.getUniqueId()); }

    public boolean isAlive(Player p) {
        PlayerData d = data(p);
        return d != null && d.alive;
    }

    public List<Player> alivePlayers() {
        List<Player> out = new ArrayList<>();
        for (PlayerData d : players.values()) {
            Player p = Bukkit.getPlayer(d.id);
            if (d.alive && p != null) out.add(p);
        }
        return out;
    }

    public void broadcast(String msg) {
        for (UUID id : players.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) Msg.send(p, msg);
        }
    }

    // ---------- lifecycle ----------
    public boolean start(Player starter) {
        if (running()) return fail(starter, "&cPerlawanan sedang berlangsung.");
        if (plugin.maps().busy()) return fail(starter, "&cPeta masih dibina.");
        List<Location> spawns = plugin.maps().points("arena.spawns");
        if (spawns.isEmpty()) return fail(starter, "&cPeta belum wujud. Guna &e/mm buildmap&c.");

        List<Player> list = new ArrayList<>();
        for (UUID id : queue) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) list.add(p);
        }
        if (list.isEmpty()) list.addAll(Bukkit.getOnlinePlayers());
        if (testMode && starter != null && !list.contains(starter)) list.add(0, starter);
        int min = testMode ? 1 : 4;
        if (list.size() < min) return fail(starter, "&cPerlu sekurang-kurangnya " + min + " pemain.");
        if (list.size() > 16) list = new ArrayList<>(list.subList(0, 16));

        players.clear();
        dead.clear();
        queue.clear();
        autoStart = -1;
        endgame = false;
        Collections.shuffle(spawns, random);
        int i = 0;
        for (Player p : list) {
            players.put(p.getUniqueId(), new PlayerData(p.getUniqueId(), p.getName()));
            save(p);
            reset(p);
            p.setGameMode(GameMode.ADVENTURE);
            p.teleport(spawns.get(i++ % spawns.size()));
            Msg.title(p, "&5&lKOTA KRISTAL VOID", "&dBersembunyilah... takdir sedang dipilih");
        }
        state = State.GRACE;
        graceLeft = 15;
        timeLeft = plugin.getConfig().getInt("settings.duration-minutes", 5) * 60;
        ticks = 0;
        hud.setup();
        return true;
    }

    private boolean fail(Player p, String msg) {
        if (p != null) Msg.send(p, msg);
        return false;
    }

    private void assignRoles() {
        List<PlayerData> list = new ArrayList<>(players.values());
        Collections.shuffle(list, random);
        int n = list.size(), i = 0;
        int murderers = Math.max(1, Math.min(plugin.getConfig().getInt("settings.murderers", 1), n - 1));
        int detectives = Math.max(0, Math.min(plugin.getConfig().getInt("settings.detectives", 1), n - murderers));
        for (int k = 0; k < murderers && i < n; k++) list.get(i++).role = Role.MURDERER;
        for (int k = 0; k < detectives && i < n; k++) list.get(i++).role = Role.DETECTIVE;
        if (plugin.getConfig().getBoolean("settings.medic", true) && i < n) list.get(i).role = Role.MEDIC;
        state = State.PLAYING;
        for (Player p : alivePlayers()) equip(p, true);
    }

    public void equip(Player p, boolean announce) {
        PlayerData d = data(p);
        p.getInventory().clear();
        p.removePotionEffect(PotionEffectType.SPEED);
        switch (d.role) {
            case MURDERER -> p.getInventory().setItem(0, Items.knife());
            case DETECTIVE -> {
                p.getInventory().setItem(0, Items.justiceBow());
                p.getInventory().setItem(9, Items.arrow());
            }
            case MEDIC -> p.getInventory().setItem(0, Items.medicRod());
            default -> { }
        }
        p.getInventory().setItem(8, Items.shopStar());
        if (endgame && d.role == Role.MURDERER) empower(p);
        if (announce) {
            Msg.title(p, d.role.color + "&l" + d.role.label.toUpperCase(), "&7" + d.role.hint);
            Msg.bar(p, "&7Peranan anda: " + d.role.color + d.role.label);
            p.playSound(p, Sound.BLOCK_END_PORTAL_SPAWN, 0.4f, 1.4f);
        }
    }

    public void cycleRole(Player p) {
        if (!testMode || state != State.PLAYING || !isAlive(p)) {
            Msg.send(p, "&cHanya semasa perlawanan ujian (selepas tempoh bertenang).");
            return;
        }
        PlayerData d = data(p);
        d.role = Role.values()[(d.role.ordinal() + 1) % Role.values().length];
        d.medicUsed = false;
        equip(p, true);
    }

    public void eliminate(Player victim, String reason) {
        PlayerData d = data(victim);
        if (d == null || !d.alive || !running()) return;
        d.alive = false;
        dead.add(d.id);
        Location at = victim.getLocation();
        combat.corpse(victim);
        if (d.role == Role.DETECTIVE) combat.dropBow(at);
        victim.getInventory().clear();
        for (PotionEffect e : victim.getActivePotionEffects()) victim.removePotionEffect(e.getType());
        victim.setGameMode(GameMode.SPECTATOR);
        Msg.title(victim, "&4&lANDA TELAH GUGUR", "&7" + reason);
        at.getWorld().playSound(at, Sound.ENTITY_ENDERMAN_DEATH, 1f, 0.6f);
        broadcast("&8Satu jiwa telah ditelan Void...");
        checkWin();
    }

    public void checkWin() {
        if (state != State.PLAYING || (testMode && players.size() < 2)) return;
        long killers = players.values().stream().filter(d -> d.alive && d.role == Role.MURDERER).count();
        long others = players.values().stream().filter(d -> d.alive && d.role != Role.MURDERER).count();
        if (killers == 0) end("&a&lRAKYAT MENANG!", "&7Pembunuh Void telah ditewaskan.");
        else if (others == 0) end("&4&lPEMBUNUH MENANG!", "&7Void menelan segala-galanya.");
    }

    public void end(String title, String sub) {
        if (!running()) return;
        state = State.LOBBY;
        String killers = String.join(", ", players.values().stream().filter(d -> d.role == Role.MURDERER).map(d -> d.name).toList());
        combat.clear();
        gold.clear();
        tempBlocks.forEach((l, data) -> l.getBlock().setBlockData(data, false));
        tempBlocks.clear();
        hud.clear();
        for (UUID id : players.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            Msg.title(p, title, sub);
            if (!killers.isEmpty()) Msg.send(p, "&7Pembunuh Void ialah: &c" + killers);
            restore(p);
        }
        players.clear();
        dead.clear();
    }

    public void shutdown() {
        end("&cTAMAT", "&7Pelayan ditutup.");
    }

    public void quit(Player p) {
        queue.remove(p.getUniqueId());
        PlayerData d = data(p);
        if (d == null) return;
        if (state == State.PLAYING) eliminate(p, "Meninggalkan perlawanan");
        if (!running()) return; // the elimination ended the match and restored everyone
        restore(p);
        players.remove(p.getUniqueId());
        dead.remove(p.getUniqueId());
        if (players.isEmpty()) end("", "");
    }

    // ---------- inventory safety (survives crashes) ----------
    private File file(Player p) {
        return new File(plugin.getDataFolder(), "saves/" + p.getUniqueId() + ".yml");
    }

    private void save(Player p) {
        YamlConfiguration y = new YamlConfiguration();
        y.set("inv", Arrays.asList(p.getInventory().getContents()));
        y.set("loc", p.getLocation());
        y.set("mode", p.getGameMode().name());
        y.set("level", p.getLevel());
        y.set("exp", (double) p.getExp());
        try { y.save(file(p)); } catch (IOException e) { plugin.getLogger().severe("Gagal simpan inventori: " + e); }
    }

    private void reset(Player p) {
        p.closeInventory();
        p.getInventory().clear();
        for (PotionEffect e : p.getActivePotionEffects()) p.removePotionEffect(e.getType());
        p.setHealth(20);
        p.setFoodLevel(20);
        p.setFireTicks(0);
        p.setLevel(0);
        p.setExp(0);
        p.setCooldown(Material.BOW, 0);
        p.setCooldown(Material.IRON_SWORD, 0);
    }

    public void restore(Player p) {
        File f = file(p);
        if (!f.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
        reset(p);
        List<?> inv = y.getList("inv", List.of());
        p.getInventory().setContents(inv.toArray(new ItemStack[0]));
        p.setGameMode(GameMode.valueOf(y.getString("mode", "SURVIVAL")));
        p.setLevel(y.getInt("level"));
        p.setExp((float) y.getDouble("exp"));
        Location lobby = plugin.maps().point("lobby");
        Location back = lobby != null ? lobby : y.getLocation("loc");
        if (back != null) p.teleport(back);
        p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        f.delete();
    }

    // ---------- abilities ----------
    public void placeTrap(Location at) {
        Location l = at.getBlock().getLocation();
        if (!l.getBlock().getType().isAir()) return;
        tempBlocks.put(l, l.getBlock().getBlockData());
        l.getBlock().setType(Material.COBWEB, false);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            BlockData old = tempBlocks.remove(l);
            if (old != null) l.getBlock().setBlockData(old, false);
        }, 200L);
    }

    private void empower(Player p) {
        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, 0, false, false));
        p.getInventory().setItem(7, Items.of(Material.COMPASS, "tracker", "&c&lPenjejak Mangsa"));
    }

    public void triggerEndgame() {
        if (state != State.PLAYING || endgame) return;
        endgame = true;
        timeLeft = Math.min(timeLeft, 60);
        for (Player p : alivePlayers()) {
            Msg.title(p, "&4&lSAAT GENTING", "&c60 saat terakhir... Pembunuh semakin ganas!");
            p.playSound(p, Sound.ENTITY_WITHER_SPAWN, 0.5f, 1.2f);
            if (data(p).role == Role.MURDERER) empower(p);
        }
    }

    // ---------- ticking ----------
    private void tick() {
        ticks++;
        if (state == State.LOBBY) {
            if (ticks % 20 == 0) lobbyTick();
            if (ticks % 5 == 0) plugin.maps().ambient();
            return;
        }
        if (ticks % 5 == 0) plugin.maps().ambient();
        combat.tick(ticks);
        gold.tick(ticks);
        if (!running()) return;
        hud.cooldowns();
        if (ticks % 10 == 0) {
            for (Player p : alivePlayers()) {
                if (plugin.maps().fellOut(p.getLocation())) {
                    List<Location> s = plugin.maps().points("arena.spawns");
                    p.setFallDistance(0);
                    p.teleport(s.get(random.nextInt(s.size())));
                }
                combat.updateCompass(p);
            }
        }
        if (ticks % 20 == 0) second();
    }

    private void lobbyTick() {
        queue.removeIf(id -> Bukkit.getPlayer(id) == null);
        int need = testMode ? 1 : 4;
        if (queue.size() < need || testMode) { autoStart = -1; return; }
        if (autoStart < 0) autoStart = plugin.getConfig().getInt("settings.auto-start-seconds", 30);
        for (UUID id : queue) Msg.bar(Bukkit.getPlayer(id), "&dGerbang Void dibuka dalam &f" + autoStart + "s");
        if (autoStart-- <= 0 && !start(null)) autoStart = -1;
    }

    private void second() {
        if (state == State.GRACE) {
            for (Player p : alivePlayers()) Msg.bar(p, "&5Takdir dipilih dalam &f&l" + graceLeft + "s");
            if (--graceLeft < 0) assignRoles();
        } else {
            timeLeft--;
            if (timeLeft <= 60) triggerEndgame();
            if (timeLeft <= 0) end("&a&lMASA TAMAT!", "&7Rakyat terselamat dari kegelapan.");
        }
        if (running()) hud.update();
    }
}
