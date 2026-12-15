package com.scape.paper.cape;

public enum CapeSourceType {
    UPLOAD("Uploaded PNG"),
    LABYMOD("LabyMod (laby.net)"),
    SKINMC("SkinMC"),
    MCSKINS("McSkins"),
    DIRECT_URL("Direct Link");

    private final String label;

    CapeSourceType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static CapeSourceType classifyUrl(String url) {
        String lower = url.toLowerCase();
        if (lower.contains("laby.net") || lower.contains("labymod.net")) {
            return LABYMOD;
        }
        if (lower.contains("skinmc.net")) {
            return SKINMC;
        }
        if (lower.contains("mcskins.net") || lower.contains("mskins.net")) {
            return MCSKINS;
        }
        return DIRECT_URL;
    }
}
