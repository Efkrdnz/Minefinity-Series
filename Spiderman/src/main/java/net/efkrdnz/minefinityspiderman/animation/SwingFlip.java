package net.efkrdnz.minefinityspiderman.animation;

public enum SwingFlip {
    BACK("webswing_flip", true),
    FRONT("webswing_frontflip", true),
    SIDE("webswing_sideflip", true),
    BULLET("webswing_bulletspin", false);

    private static final double INVERTED_FROM = 0.205;
    private static final double INVERTED_TO = 0.614;
    private final String baseName;
    private final boolean turnsOver;

    SwingFlip(String baseName, boolean turnsOver) {
        this.baseName = baseName;
        this.turnsOver = turnsOver;
    }

    public boolean isInvertedAt(double progress) {
        return this.turnsOver && progress >= 0.205 && progress <= 0.614;
    }

    public String clipName(boolean left) {
        return this.baseName + (left ? "_left" : "_right");
    }
}
