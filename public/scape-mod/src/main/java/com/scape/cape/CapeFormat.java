package com.scape.cape;

public enum CapeFormat {
    ORIGINAL_MINECRAFT("Minecraft 64x32"),
    SKINMC("SkinMC"),
    LABYMOD("LabyMod -> Auto Elytra"),
    CUSTOM_PORTRAIT("Custom -> Auto Cape + Elytra");

    private final String displayName;

    CapeFormat(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
