package my.voidmm.game;

public enum Role {
    MURDERER("&c", "Pembunuh Void", "Hapuskan semua saksi..."),
    DETECTIVE("&9", "Detektif Diraja", "Cari pembunuh. Jangan tersalah panah."),
    INNOCENT("&a", "Rakyat Stesen", "Bertahan. Perhatikan. Kumpul Emas Void."),
    MEDIC("&b", "Tabib Kristal", "Lindungi satu nyawa dengan tongkat anda.");

    public final String color, label, hint;

    Role(String color, String label, String hint) {
        this.color = color;
        this.label = label;
        this.hint = hint;
    }
}
