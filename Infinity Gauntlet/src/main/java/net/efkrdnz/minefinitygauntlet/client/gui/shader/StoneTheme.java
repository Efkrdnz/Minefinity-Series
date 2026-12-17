package net.efkrdnz.minefinitygauntlet.client.gui.shader;

public enum StoneTheme {
    SPACE(5032959, 3235071, 0.0F),
    POWER(14964223, 8072447, 1.0F),
    REALITY(16730709, 10228791, 2.0F),
    TIME(5111697, 1415788, 3.0F),
    SOUL(16756034, 15027991, 4.0F),
    MIND(16771419, 16751896, 5.0F),
    INFINITY(16777215, 9200383, 6.0F),
    TRACKER(5761535, 1535658, 7.0F);

    private final int primary;
    private final int secondary;
    private final float mode;

    StoneTheme(int primary, int secondary, float mode) {
        this.primary = primary;
        this.secondary = secondary;
        this.mode = mode;
    }

    public int primary() {
        return this.primary;
    }

    public int secondary() {
        return this.secondary;
    }

    public float mode() {
        return this.mode;
    }

    public float red() {
        return (this.primary >> 16 & 0xFF) / 255.0F;
    }

    public float green() {
        return (this.primary >> 8 & 0xFF) / 255.0F;
    }

    public float blue() {
        return (this.primary & 0xFF) / 255.0F;
    }

    public float secondaryRed() {
        return (this.secondary >> 16 & 0xFF) / 255.0F;
    }

    public float secondaryGreen() {
        return (this.secondary >> 8 & 0xFF) / 255.0F;
    }

    public float secondaryBlue() {
        return (this.secondary & 0xFF) / 255.0F;
    }
}
