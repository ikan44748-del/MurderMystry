package my.voidmm.map;

import java.util.Random;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Lectern;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;

/** Designs the "Kota Kristal Void". Pure planning; MapManager does the placing. */
public final class CitadelGenerator {
    private static final int C = 60; // centre
    private final Blueprint b = new Blueprint();
    private final Random r = new Random(1337);

    public Blueprint generate() {
        island();
        perimeter();
        courtyards();
        atrium();
        wing(38, 6, 82, 34, BlockFace.SOUTH, true);
        wing(38, 86, 82, 114, BlockFace.NORTH, false);   // conservatory: glass roof
        wing(6, 38, 34, 82, BlockFace.EAST, false);      // observatory: dome
        wing(86, 38, 114, 82, BlockFace.WEST, true);
        corridors();
        library();
        observatory();
        conservatory();
        banquet();
        catacombs();
        b.connect();
        points();
        return b;
    }

    private String pick(String... options) { return options[r.nextInt(options.length)]; }

    private boolean footprint(int x, int z, int shrink) {
        int lo = shrink, hi = Blueprint.SIZE - 1 - shrink, round = 5;
        if (x < lo || z < lo || x > hi || z > hi) return false;
        int dx = Math.max(0, Math.max(lo + round - x, x - (hi - round)));
        int dz = Math.max(0, Math.max(lo + round - z, z - (hi - round)));
        return dx * dx + dz * dz <= round * round;
    }

    // ---------- exterior ----------
    private void island() {
        for (int x = 0; x < 120; x++) for (int z = 0; z < 120; z++) {
            b.fill(x, 1, z, x, 25, z, "air");
            if (footprint(x, z, 0)) {
                b.set(x, 0, z, (x % 6 == 0 || z % 6 == 0) ? "purpur_block" : "end_stone_bricks");
                b.fill(x, -5, z, x, -1, z, "end_stone");
            }
            for (int layer = 1; layer <= 7; layer++) {
                if (footprint(x, z, layer * 6 + r.nextInt(3))) b.set(x, -5 - layer, z, pick("end_stone", "end_stone", "end_stone", "obsidian"));
            }
        }
        for (int gx = 10; gx <= 110; gx += 12) for (int gz = 10; gz <= 110; gz += 12) {
            int x = gx + r.nextInt(5) - 2, z = gz + r.nextInt(5) - 2;
            int top = -6;
            while (b.get(x, top - 1, z) != null) top--;
            int bottom = Math.max(Blueprint.MIN_Y, top - 4 - r.nextInt(9));
            for (int y = top; y >= bottom; y--) {
                int rad = Math.round(2.4f * (y - bottom) / Math.max(1, top - bottom));
                for (int dx = -rad; dx <= rad; dx++) for (int dz = -rad; dz <= rad; dz++) {
                    if (dx * dx + dz * dz <= rad * rad) b.set(x + dx, y, z + dz, pick("end_stone", "obsidian", "crying_obsidian"));
                }
            }
            b.drips.add(new int[]{x, bottom - 1, z});
        }
    }

    private void perimeter() {
        for (int i = 2; i <= 117; i++) {
            wallSlice(i, 2, i);
            wallSlice(i, 117, i);
            wallSlice(2, i, i);
            wallSlice(117, i, i);
        }
        for (int[] c : new int[][]{{7, 7}, {112, 7}, {7, 112}, {112, 112}}) spire(c[0], c[1]);
    }

    private void wallSlice(int x, int z, int i) {
        int m = i % 8;
        for (int y = 1; y <= 9; y++) {
            String s = "end_stone_bricks";
            if (m == 0) s = "purpur_pillar";
            else if (m >= 3 && m <= 5 && y >= 3 && y <= 6) s = y % 2 == 0 ? "magenta_stained_glass" : "purple_stained_glass";
            else if (m == 4 && y == 7) s = "purple_stained_glass";
            b.set(x, y, z, s);
        }
        b.set(x, 10, z, m == 0 ? "sea_lantern" : "polished_blackstone_wall");
        b.fill(x, 11, z, x, 25, z, "barrier");
    }

    private void spire(int cx, int cz) {
        for (int y = 1; y <= 22; y++) {
            int rad = y < 14 ? 3 : y < 19 ? 2 : y < 22 ? 1 : 0;
            for (int dx = -rad; dx <= rad; dx++) for (int dz = -rad; dz <= rad; dz++) {
                if (dx * dx + dz * dz <= rad * rad + 1) b.set(cx + dx, y, cz + dz, y % 6 == 0 ? "purpur_pillar" : "end_stone_bricks");
            }
        }
        b.set(cx, 22, cz, "sea_lantern");
        b.decor.add((w, o) -> w.spawn(o.clone().add(cx + .5, 23, cz + .5), EnderCrystal.class, e -> {
            e.setShowingBottom(false);
            e.addScoreboardTag("vmm_map");
        }));
    }

    // ---------- courtyards ----------
    private void courtyards() {
        for (int[] c : new int[][]{{22, 22}, {97, 22}, {22, 97}, {97, 97}}) {
            int cx = c[0], cz = c[1];
            for (int dx = -8; dx <= 8; dx++) for (int dz = -8; dz <= 8; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d <= 8) b.set(cx + dx, 0, cz + dz, d > 6 ? "purpur_block" : pick("end_stone", "end_stone", "purple_concrete_powder"));
            }
            chorusTree(cx, cz, 6);
            chorusTree(cx - 5, cz + 3, 4);
            chorusTree(cx + 4, cz - 5, 4);
            for (int s : new int[]{-10, 10}) {
                lampPost(cx + s, cz + s);
                lampPost(cx + s, cz - s);
                for (int k = -2; k <= 2; k++) {
                    b.set(cx + k, 1, cz + s, "purpur_stairs[facing=" + (s < 0 ? "north" : "south") + "]");
                    b.set(cx + s, 1, cz + k, "purpur_stairs[facing=" + (s < 0 ? "west" : "east") + "]");
                }
            }
        }
    }

    private void lampPost(int x, int z) {
        b.fill(x, 1, z, x, 3, z, "polished_blackstone_wall");
        b.set(x, 4, z, "sea_lantern");
        b.set(x, 5, z, "purpur_slab");
    }

    private void chorusTree(int x, int z, int h) {
        b.set(x, 0, z, "end_stone");
        b.fill(x, 1, z, x, h, z, "chorus_plant");
        b.set(x, h + 1, z, "chorus_flower[age=5]");
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            if (r.nextBoolean()) continue;
            int y = h / 2 + 1 + r.nextInt(Math.max(1, h / 2));
            b.set(x + d[0], y, z + d[1], "chorus_plant");
            b.set(x + d[0], y + 1, z + d[1], "chorus_flower[age=5]");
        }
    }

    // ---------- atrium ----------
    private void atrium() {
        for (int dx = -22; dx <= 22; dx++) for (int dz = -22; dz <= 22; dz++) {
            double d = Math.sqrt(dx * dx + dz * dz), a = (Math.toDegrees(Math.atan2(dz, dx)) + 360) % 360;
            int x = C + dx, z = C + dz;
            if (d > 22.5) continue;
            b.set(x, 0, z, (int) d % 5 == 0 ? "purpur_block" : (int) (a / 30) % 2 == 0 ? "polished_blackstone_bricks" : "end_stone_bricks");
            boolean cardinal = Math.abs(dx) <= 2 || Math.abs(dz) <= 2;
            if (d > 21.5) {
                boolean pillar = a % 30 < 3;
                for (int y = 1; y <= 19; y++) {
                    boolean window = !pillar && a % 30 > 8 && a % 30 < 23 && ((y >= 3 && y <= 7) || (y >= 13 && y <= 17));
                    b.set(x, y, z, pillar ? "purpur_pillar" : window ? (y % 2 == 0 ? "magenta_stained_glass" : "purple_stained_glass") : "end_stone_bricks");
                }
                if (cardinal) {
                    b.fill(x, 1, z, x, 6, z, "air");
                    b.fill(x, 11, z, x, 15, z, "air");
                    b.set(x, 7, z, "purpur_block");
                }
            }
            // dome
            int dome = d > 18 ? 20 : d > 13 ? 21 : d > 7 ? 22 : 23;
            boolean rib = d > 7 && (a % 45 < 4 || d > 21.5);
            b.set(x, dome, z, rib ? "purpur_block" : "purple_stained_glass");
            // balcony, railing, under-lights
            if (d > 16.5 && d <= 21.5) {
                b.set(x, 10, z, d > 19 && d <= 20 && a % 20 < 4 ? "sea_lantern" : "purpur_block");
                boolean stairTop = (a >= 72 && a <= 90) || (a >= 252 && a <= 270);
                if (d <= 17.5 && !stairTop) b.set(x, 11, z, a % 15 < 4 ? "purpur_pillar" : "iron_bars");
            }
            // two curved half-step staircases
            if (d > 13.5 && d <= 16.5) {
                for (int a0 : new int[]{5, 185}) {
                    if (a < a0 || a > a0 + 80) continue;
                    int h = (int) Math.round((a - a0) / 80 * 19) + 1;
                    if (h % 2 == 1) b.set(x, 1 + (h - 1) / 2, z, "purpur_slab[type=bottom]");
                    else b.set(x, h / 2, z, "purpur_slab[type=top]");
                }
            }
        }
        fountain();
        for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) chandelier(C + sx * 7, C + sz * 7);
        lounge(C - 9, C + 9);
        lounge(C + 9, C - 9);
    }

    private void fountain() {
        for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++) {
            double d = Math.sqrt(dx * dx + dz * dz);
            int x = C + dx, z = C + dz;
            if (d > 7.4) continue;
            b.set(x, 0, z, "prismarine_bricks");
            if (d > 6.2) b.set(x, 1, z, "dark_prismarine");
            else b.set(x, 1, z, "water");
            if (d <= 3.4) b.set(x, 3, z, d > 2.4 ? "sea_lantern" : "prismarine_bricks");
            if (d <= 1.5) b.set(x, 5, z, "purple_stained_glass");
            if (d > 0 && d <= 1) {
                b.set(x, 1, z, "prismarine");
                b.set(x, 2, z, "prismarine");
                b.set(x, 7, z, "sea_lantern");
            }
        }
        b.fill(C - 1, -1, C - 1, C + 1, -1, C + 1, "iron_block");
        b.set(C, 0, C, "beacon");
        b.fill(C, 1, C, C, 8, C, "purple_stained_glass"); // tints the beam
    }

    private void chandelier(int x, int z) {
        b.fill(x, 17, z, x, 21, z, "chain");
        b.set(x, 16, z, "purpur_pillar");
        b.set(x, 15, z, "sea_lantern");
        b.set(x + 1, 16, z, "end_rod[facing=east]");
        b.set(x - 1, 16, z, "end_rod[facing=west]");
        b.set(x, 16, z + 1, "end_rod[facing=south]");
        b.set(x, 16, z - 1, "end_rod[facing=north]");
    }

    private void lounge(int x, int z) {
        for (int k = -1; k <= 1; k++) {
            b.set(x + k, 1, z - 2, "purpur_stairs[facing=north]");
            b.set(x + k, 1, z + 2, "purpur_stairs[facing=south]");
        }
        b.set(x, 1, z, "purpur_slab[type=top]");
        b.set(x, 2, z, "potted_flowering_azalea_bush");
        b.set(x - 2, 1, z, "flowering_azalea");
        b.set(x + 2, 1, z, "end_stone");
        b.set(x + 2, 2, z, "chorus_flower[age=5]");
    }

    // ---------- shared wing shell ----------
    private void wing(int x0, int z0, int x1, int z1, BlockFace door, boolean roof) {
        int mx = (x0 + x1) / 2, mz = (z0 + z1) / 2;
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
            int in = Math.min(Math.min(x - x0, x1 - x), Math.min(z - z0, z1 - z));
            b.set(x, 0, z, "polished_blackstone_bricks");
            if (roof) b.set(x, 19, z, (x % 7 == 0 || z % 7 == 0) ? "purpur_block" : in % 5 == 3 ? "sea_lantern" : "end_stone_bricks");
            if (edge) {
                int along = (x == x0 || x == x1) ? z - z0 : x - x0;
                for (int y = 1; y <= 19; y++) {
                    int m = along % 7;
                    boolean window = m >= 2 && m <= 4 && ((y >= 3 && y <= 7) || (y >= 13 && y <= 16));
                    b.set(x, y, z, m == 0 ? "purpur_pillar" : window ? (m == 3 ? "magenta_stained_glass" : "purple_stained_glass") : "end_stone_bricks");
                }
            } else if (in <= 4) {
                b.set(x, 10, z, in == 3 && (x + z) % 6 == 0 ? "sea_lantern" : "purpur_block");
                if (in == 4) {
                    b.set(x, 11, z, "iron_bars");
                    if ((x + z) % 7 == 0) {
                        b.fill(x, 1, z, x, 9, z, "purpur_pillar");
                        b.set(x, 11, z, "purpur_pillar");
                    }
                }
            }
        }
        // doorways: atrium side (both floors) and courtyard sides
        if (door == BlockFace.SOUTH || door == BlockFace.NORTH) {
            int z = door == BlockFace.SOUTH ? z1 : z0;
            b.fill(mx - 2, 1, z, mx + 2, 6, z, "air");
            b.fill(mx - 2, 11, z, mx + 2, 14, z, "air");
            b.fill(x0, 1, mz - 1, x0, 4, mz + 1, "air");
            b.fill(x1, 1, mz - 1, x1, 4, mz + 1, "air");
        } else {
            int x = door == BlockFace.EAST ? x1 : x0;
            b.fill(x, 1, mz - 2, x, 6, mz + 2, "air");
            b.fill(x, 11, mz - 2, x, 14, mz + 2, "air");
            b.fill(mx - 1, 1, z0, mx + 1, 4, z0, "air");
            b.fill(mx - 1, 1, z1, mx + 1, 4, z1, "air");
        }
    }

    /** Ground corridor with a sky-bridge above it, atrium to each wing. */
    private void corridors() {
        for (int dir = 0; dir < 4; dir++) {
            for (int step = 22; step <= 25; step++) {
                for (int off = -3; off <= 3; off++) {
                    int x = dir == 0 || dir == 1 ? C + off : dir == 2 ? C - step : C + step;
                    int z = dir == 2 || dir == 3 ? C + off : dir == 0 ? C - step : C + step;
                    boolean side = Math.abs(off) == 3;
                    b.set(x, 0, z, Math.abs(off) <= 1 ? "purpur_block" : "end_stone_bricks");
                    b.set(x, 10, z, "purpur_block");
                    b.set(x, 16, z, off == 0 ? "sea_lantern" : "purple_stained_glass");
                    if (side) {
                        b.fill(x, 1, z, x, 9, z, "end_stone_bricks");
                        b.fill(x, 11, z, x, 12, z, "iron_bars");
                        b.fill(x, 13, z, x, 15, z, step % 2 == 0 ? "purpur_pillar" : "purple_stained_glass");
                        if (step == 23 || step == 24) b.fill(x, 1, z, x, 3, z, "air");
                    } else {
                        b.fill(x, 1, z, x, 9, z, "air");
                        b.fill(x, 11, z, x, 15, z, "air");
                        if (off == 0 && step == 24) b.set(x, 9, z, "lantern[hanging=true]");
                    }
                }
            }
        }
    }

    // ---------- north: library ----------
    private void library() {
        for (int x = 39; x <= 81; x++) {
            if (Math.abs(x - 60) > 3) b.fill(x, 1, 7, x, 7, 7, x % 5 == 0 ? "dark_oak_log" : "bookshelf");
        }
        for (int z = 7; z <= 33; z++) {
            if (Math.abs(z - 20) <= 2) continue;
            b.fill(39, 1, z, 39, 7, z, z % 5 == 0 ? "dark_oak_log" : "bookshelf");
            b.fill(81, 1, z, 81, 7, z, z % 5 == 0 ? "dark_oak_log" : "bookshelf");
        }
        for (int x : new int[]{50, 54, 66, 70}) {
            b.fill(x, 1, 12, x, 5, 18, "bookshelf");
            b.fill(x, 1, 23, x, 5, 28, "bookshelf");
            for (int z : new int[]{12, 18, 23, 28}) {
                b.fill(x, 1, z, x, 6, z, "dark_oak_log");
                b.set(x, 7, z, "purpur_slab");
            }
        }
        for (int z = 9; z <= 33; z++) for (int x = 58; x <= 62; x++) if (b.empty(x, 1, z)) b.set(x, 1, z, x == 60 ? "magenta_carpet" : "black_carpet");
        for (int z : new int[]{14, 26}) for (int x : new int[]{44, 76}) {
            b.fill(x - 1, 1, z, x + 1, 1, z, "dark_oak_slab[type=top]");
            b.set(x, 2, z, "lantern");
            b.set(x - 1, 2, z, "potted_crimson_fungus");
            b.set(x, 1, z - 1, "dark_oak_stairs[facing=north]");
            b.set(x, 1, z + 1, "dark_oak_stairs[facing=south]");
        }
        for (int x : new int[]{56, 64}) {
            b.set(x, 1, 10, "lectern[facing=south]");
            b.decor.add((w, o) -> {
                if (o.clone().add(x, 1, 10).getBlock().getState() instanceof Lectern lectern) {
                    ItemStack book = new ItemStack(Material.WRITTEN_BOOK);
                    BookMeta meta = (BookMeta) book.getItemMeta();
                    meta.setTitle("Arkib Void");
                    meta.setAuthor("Pustakawan");
                    meta.addPage("Di sebalik lukisan, kegelapan menyimpan jalan...");
                    book.setItemMeta(meta);
                    lectern.getInventory().addItem(book);
                }
            });
        }
        // secret painting on the north wall
        b.fill(59, 1, 7, 61, 4, 7, "dark_oak_planks");
        b.decor.add((w, o) -> w.spawn(o.clone().add(60, 2, 8), Painting.class, p -> {
            p.setFacingDirection(BlockFace.SOUTH, true);
            p.addScoreboardTag("vmm_map");
            p.addScoreboardTag("vmm_secret");
        }));
    }

    // ---------- west: observatory ----------
    private void observatory() {
        for (int x = 6; x <= 34; x++) for (int z = 38; z <= 82; z++) {
            double nx = (x - 20) / 14.5, nz = (z - 60) / 22.5, m = Math.max(Math.abs(nx), Math.abs(nz));
            int y = 19 + (int) Math.round((1 - m) * 5);
            b.set(x, y, z, x == 20 || z == 60 ? "purpur_block" : "tinted_glass");
            if (y > 19) b.set(x, y - 1, z, "tinted_glass"); // closes gaps between rings
        }
        for (int z = 43; z <= 49; z += 2) {
            b.set(7, 1, z, "polished_blackstone");
            b.set(7, 2, z, "brewing_stand");
            b.set(7, 1, z + 1, "water_cauldron[level=3]");
        }
        b.set(12, 1, 74, "enchanting_table");
        for (int k = -2; k <= 2; k++) {
            b.fill(10, 1, 74 + k, 10, 2, 74 + k, "bookshelf");
            b.fill(12 + k, 1, 76, 12 + k, 2, 76, "bookshelf");
        }
        // telescope aimed north-west at the sky
        b.fill(19, 1, 46, 21, 1, 48, "polished_blackstone_bricks");
        b.fill(20, 2, 47, 20, 3, 47, "polished_blackstone_wall");
        for (int k = 0; k <= 4; k++) {
            b.set(20 - k, 4 + k, 47, "cut_copper");
            b.set(20 - k, 4 + k, 46, k == 4 ? "tinted_glass" : "cut_copper");
        }
        b.set(21, 4, 47, "end_rod[facing=east]");
        for (int[] c : new int[][]{{9, 56}, {9, 66}, {28, 42}, {28, 78}, {16, 68}}) {
            b.fill(c[0] - 1, 1, c[1], c[0] + 1, 1, c[1], "amethyst_block");
            b.set(c[0], 2, c[1], "amethyst_block");
            b.set(c[0], 3, c[1], "amethyst_cluster[facing=up]");
            b.set(c[0] + 1, 2, c[1], "amethyst_cluster[facing=up]");
            b.set(c[0] - 1, 2, c[1], "large_amethyst_bud[facing=up]");
        }
        for (int z = 52; z <= 68; z += 8) lampPost(24, z);
    }

    // ---------- south: conservatory ----------
    private void conservatory() {
        for (int x = 39; x <= 81; x++) for (int z = 87; z <= 113; z++) {
            boolean path = Math.abs(x - 60) <= 2 || Math.abs(z - 100) <= 1;
            String ground = path ? pick("stone_bricks", "mossy_stone_bricks", "cracked_stone_bricks")
                    : pick("moss_block", "warped_nylium", "crimson_nylium", "end_stone");
            b.set(x, 0, z, ground);
            if (!path && r.nextInt(6) == 0) {
                if (ground.equals("warped_nylium")) b.set(x, 1, z, "warped_roots");
                if (ground.equals("crimson_nylium")) b.set(x, 1, z, "crimson_roots");
                if (ground.equals("moss_block")) b.set(x, 1, z, "azalea");
            }
            b.set(x, 19, z, x % 6 == 0 || z % 6 == 0 ? "purpur_block" : "purple_stained_glass");
            if (x % 4 == 0 && z % 4 == 0) {
                int len = 2 + r.nextInt(4);
                for (int k = 1; k < len; k++) b.set(x, 19 - k, z, "cave_vines_plant[berries=" + r.nextBoolean() + "]");
                b.set(x, 19 - len, z, "cave_vines[berries=true]");
            }
        }
        for (int[] c : new int[][]{{46, 93}, {52, 108}, {69, 92}, {75, 107}, {68, 106}, {51, 94}}) chorusTree(c[0], c[1], 4 + r.nextInt(3));
        for (int[] c : new int[][]{{43, 90}, {77, 90}, {43, 110}, {77, 110}, {56, 112}, {64, 112}}) {
            b.set(c[0], 1, c[1], "shroomlight");
            b.set(c[0], 2, c[1], "flowering_azalea_leaves[persistent=true]");
        }
        for (int z : new int[]{95, 105}) for (int k = 0; k < 3; k++) {
            b.set(55 + k, 1, z, "spruce_stairs[facing=" + (z == 95 ? "north" : "south") + "]");
            b.set(63 + k, 1, z, "spruce_stairs[facing=" + (z == 95 ? "north" : "south") + "]");
        }
    }

    // ---------- east: banquet hall & kitchen ----------
    private void banquet() {
        for (int x : new int[]{94, 104}) {
            for (int z = 46; z <= 68; z++) {
                b.set(x, 1, z, "dark_oak_slab[type=top]");
                if (z % 6 == 0) b.set(x, 2, z, "cake");
                else if (z % 3 == 0) b.set(x, 2, z, "purple_candle[candles=3,lit=true]");
                if (z % 2 == 0) {
                    b.set(x - 1, 1, z, "dark_oak_stairs[facing=west]");
                    b.set(x + 1, 1, z, "dark_oak_stairs[facing=east]");
                }
            }
        }
        for (int z = 46; z <= 68; z++) b.set(99, 1, z, "magenta_carpet");
        for (int z : new int[]{42, 49, 71, 78}) {
            b.decor.add((w, o) -> w.spawn(o.clone().add(112.5, 1, z + .5), ArmorStand.class, s -> {
                s.setRotation(90, 0);
                s.getEquipment().setHelmet(new ItemStack(Material.GOLDEN_HELMET));
                s.getEquipment().setChestplate(new ItemStack(Material.NETHERITE_CHESTPLATE));
                s.getEquipment().setLeggings(new ItemStack(Material.NETHERITE_LEGGINGS));
                s.getEquipment().setBoots(new ItemStack(Material.GOLDEN_BOOTS));
                s.addScoreboardTag("vmm_map");
            }));
        }
        for (int z : new int[]{53, 67}) {
            b.decor.add((w, o) -> w.spawn(o.clone().add(113, 3, z), ItemFrame.class, f -> {
                f.setFacingDirection(BlockFace.WEST, true);
                f.setItem(new ItemStack(Material.GOLDEN_APPLE));
                f.addScoreboardTag("vmm_map");
            }));
        }
        // hearth and chimney
        b.fill(111, 1, 57, 113, 4, 63, "polished_blackstone_bricks");
        b.fill(111, 1, 59, 112, 3, 61, "air");
        b.fill(112, 1, 59, 112, 1, 61, "soul_campfire[lit=true,facing=west]");
        b.fill(112, 5, 59, 113, 18, 61, "blackstone");
        b.fill(111, 4, 58, 111, 4, 62, "polished_blackstone_brick_slab[type=top]");
        // pantry
        for (int x = 104; x <= 110; x += 2) {
            b.set(x, 1, 81, "barrel[facing=up]");
            b.set(x, 2, 81, x % 4 == 0 ? "purple_shulker_box" : "barrel[facing=north]");
            b.set(x + 1, 1, 81, "barrel[facing=north]");
        }
        b.set(88, 1, 80, "smoker[facing=north]");
        b.set(89, 1, 80, "crafting_table");
        b.set(90, 1, 80, "water_cauldron[level=3]");
        for (int z = 46; z <= 74; z += 14) {
            b.fill(99, 16, z, 99, 18, z, "chain");
            b.set(99, 15, z, "soul_lantern[hanging=true]");
        }
    }

    // ---------- under-floor catacombs ----------
    private void catacombs() {
        tunnel(60, 10, 46, 10);
        tunnel(46, 10, 46, 100);
        tunnel(46, 72, 100, 72);
        tunnel(46, 100, 54, 100);
        ladder(46, 20);
        ladder(100, 72);
        ladder(54, 100);
    }

    private void tunnel(int x1, int z1, int x2, int z2) {
        int n = 0;
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++, n++) {
            for (int dx = 0; dx <= 1; dx++) for (int dz = 0; dz <= 1; dz++) {
                b.set(x + dx, -4, z + dz, pick("polished_blackstone_bricks", "cracked_polished_blackstone_bricks"));
                b.fill(x + dx, -3, z + dz, x + dx, -2, z + dz, "air");
                b.set(x + dx, -1, z + dz, "deepslate_bricks");
            }
            if (n % 8 == 4) b.set(x, -2, z, "soul_lantern[hanging=true]");
            if (n % 11 == 7) b.set(x + 1, -2, z + 1, "cobweb");
        }
    }

    private void ladder(int x, int z) {
        b.fill(x, -3, z - 1, x, -1, z - 1, "deepslate_bricks");
        b.fill(x, -3, z, x, -1, z, "ladder[facing=south]");
        b.set(x, 0, z, "dark_oak_trapdoor[half=top,open=false,facing=south]");
        b.fill(x, 1, z, x, 2, z, "air");
    }

    // ---------- spawn & gold points ----------
    private boolean standable(int x, int y, int z) {
        String below = b.get(x, y - 1, z);
        if (below == null || !b.empty(x, y, z) || !b.empty(x, y + 1, z)) return false;
        return below.endsWith("bricks") || below.endsWith("_block") || below.equals("end_stone") || below.endsWith("nylium");
    }

    private void points() {
        // {minX, maxX, minZ, maxZ, y}
        int[][] zones = {
            {41, 79, 9, 32, 1}, {8, 32, 41, 79, 1}, {41, 79, 89, 111, 1}, {88, 110, 41, 78, 1},
            {48, 72, 48, 72, 1}, {10, 34, 10, 34, 1}, {85, 109, 85, 109, 1}, {85, 109, 10, 34, 1},
            {41, 79, 7, 9, 11}, {10, 34, 85, 109, 1}, {40, 80, 40, 80, 11}
        };
        fillPoints(b.spawns, zones, 24, 9);
        fillPoints(b.gold, zones, 40, 4);
    }

    private void fillPoints(java.util.List<int[]> out, int[][] zones, int count, int spacing) {
        for (int tries = 0; tries < 20000 && out.size() < count; tries++) {
            int[] q = zones[tries % zones.length];
            int x = q[0] + r.nextInt(q[1] - q[0] + 1), z = q[2] + r.nextInt(q[3] - q[2] + 1), y = q[4];
            if (!standable(x, y, z)) continue;
            if (out.stream().anyMatch(o -> o[1] == y && Math.abs(o[0] - x) + Math.abs(o[2] - z) < spacing)) continue;
            out.add(new int[]{x, y, z});
        }
    }
}
