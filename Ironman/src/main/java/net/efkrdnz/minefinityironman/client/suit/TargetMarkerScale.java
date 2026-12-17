package net.efkrdnz.minefinityironman.client.suit;

final class TargetMarkerScale {
    private TargetMarkerScale() {
    }

    static double worldUnitsPerGuiPixel(double viewDepth, float verticalProjectionScale, int guiHeight) {
        if (Double.isFinite(viewDepth) && !(viewDepth <= 0.0)) {
            if (!Float.isFinite(verticalProjectionScale) || Math.abs(verticalProjectionScale) <= 1.0E-6F) {
                throw new IllegalArgumentException("Projection scale must be finite and non-zero");
            } else if (guiHeight <= 0) {
                throw new IllegalArgumentException("GUI height must be positive");
            } else {
                return viewDepth * 2.0 / (Math.abs(verticalProjectionScale) * guiHeight);
            }
        } else {
            throw new IllegalArgumentException("View depth must be positive and finite");
        }
    }
}
