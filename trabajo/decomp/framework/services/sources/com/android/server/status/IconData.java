package com.android.server.status;

/* loaded from: classes.dex */
public class IconData {
    public static final int ICON = 2;
    public static final int TEXT = 1;
    public int iconId;
    public int iconLevel;
    public String iconPackage;
    public int number;
    public String slot;
    public CharSequence text;
    public int type;

    private IconData() {
    }

    public static IconData makeIcon(String slot, String iconPackage, int iconId, int iconLevel, int number) {
        IconData data = new IconData();
        data.type = 2;
        data.slot = slot;
        data.iconPackage = iconPackage;
        data.iconId = iconId;
        data.iconLevel = iconLevel;
        data.number = number;
        return data;
    }

    public static IconData makeText(String slot, CharSequence text) {
        IconData data = new IconData();
        data.type = 1;
        data.slot = slot;
        data.text = text;
        return data;
    }

    public void copyFrom(IconData that) {
        this.type = that.type;
        this.slot = that.slot;
        this.iconPackage = that.iconPackage;
        this.iconId = that.iconId;
        this.iconLevel = that.iconLevel;
        this.number = that.number;
        this.text = that.text;
    }

    /* renamed from: clone, reason: merged with bridge method [inline-methods] */
    public IconData m0clone() {
        IconData that = new IconData();
        that.copyFrom(this);
        return that;
    }

    public String toString() {
        if (this.type == 1) {
            return "IconData(slot=" + (this.slot != null ? "'" + this.slot + "'" : "null") + " text='" + ((Object) this.text) + "')";
        }
        if (this.type == 2) {
            return "IconData(slot=" + (this.slot != null ? "'" + this.slot + "'" : "null") + " package=" + this.iconPackage + " iconId=" + Integer.toHexString(this.iconId) + " iconLevel=" + this.iconLevel + ")";
        }
        return "IconData(type=" + this.type + ")";
    }
}
