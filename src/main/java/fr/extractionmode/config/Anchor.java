package fr.extractionmode.config;

/** Point d'ancrage d'un élément du HUD. */
public enum Anchor {
    TOP_LEFT, TOP_CENTER, TOP_RIGHT,
    MIDDLE_LEFT, MIDDLE_RIGHT,
    BOTTOM_LEFT, BOTTOM_CENTER, BOTTOM_RIGHT;

    public int x(int screenW, int boxW) {
        return switch (this) {
            case TOP_LEFT, MIDDLE_LEFT, BOTTOM_LEFT -> 0;
            case TOP_CENTER, BOTTOM_CENTER -> (screenW - boxW) / 2;
            default -> screenW - boxW;
        };
    }

    public int y(int screenH, int boxH) {
        return switch (this) {
            case TOP_LEFT, TOP_CENTER, TOP_RIGHT -> 0;
            case MIDDLE_LEFT, MIDDLE_RIGHT -> (screenH - boxH) / 2;
            default -> screenH - boxH;
        };
    }
}
