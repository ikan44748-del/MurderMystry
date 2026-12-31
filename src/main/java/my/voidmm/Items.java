package my.voidmm;

import java.util.Arrays;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

public final class Items {
    public static final NamespacedKey ID = new NamespacedKey("voidmm", "id");

    public static ItemStack of(Material m, String id, String name, String... lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.setDisplayName(Msg.c(name));
        meta.setLore(Arrays.stream(lore).map(Msg::c).toList());
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_UNBREAKABLE);
        meta.setUnbreakable(true);
        meta.getPersistentDataContainer().set(ID, PersistentDataType.STRING, id);
        it.setItemMeta(meta);
        return it;
    }

    public static String id(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return "";
        String s = it.getItemMeta().getPersistentDataContainer().get(ID, PersistentDataType.STRING);
        return s == null ? "" : s;
    }

    public static ItemStack knife() {
        return of(Material.IRON_SWORD, "knife", "&5&lPisau Kristal", "&7Satu tikaman membawa maut.", "&dKlik kanan: baling pisau (10s)");
    }

    public static ItemStack justiceBow() {
        ItemStack bow = of(Material.BOW, "justice", "&6&lBusur Keadilan", "&7Hanya untuk yang berhati suci.", "&cTersalah sasar, anda turut terkorban.");
        bow.addUnsafeEnchantment(Enchantment.INFINITY, 1);
        return bow;
    }

    public static ItemStack emergencyBow() {
        return of(Material.BOW, "emergency", "&e&lBusur Kecemasan", "&7Satu anak panah. Satu peluang.");
    }

    public static ItemStack arrow() { return of(Material.ARROW, "arrow", "&fAnak Panah Takdir"); }

    public static ItemStack medicRod() {
        return of(Material.BLAZE_ROD, "medic", "&b&lTongkat Penyelamat", "&7Klik kanan pemain untuk memberi perisai emas.", "&7Sekali guna.");
    }

    public static ItemStack shopStar() {
        return of(Material.NETHER_STAR, "shop", "&d&lKedai Taktikal", "&7Klik kanan untuk membeli.");
    }
}
