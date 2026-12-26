package de.esolutions.hmi.widgets.audi.base;
/** Stands in for the MMI's class of the same name: a theme can bring its own version of any of the MMI's pictures (DIR/THEME_FOLDER_NUMBER.png). */
public class HMIImage {
    public static final int PIXEL_FORMAT_A8 = 0, PIXEL_FORMAT_RGB888 = 2, PIXEL_FORMAT_PALETTE = 3, PIXEL_FORMAT_LA88 = 4, PIXEL_FORMAT_RGBA8888 = 6;
    private final int format, flags; private final String path; private String own; private int asked = -1;
    public HMIImage(String p, int f) { this(p, f, 0); }
    public HMIImage(String p, int f, int fl) { path = p; format = f; flags = fl; if (AbstractWidget.framework != null) de.esolutions.hmi.widgets.audi.evo.high.widgets.OwnPages.start(); }
    public int getFormat() { return format; }
    public String getPath() {
        int t = OwnTheme.now();
        if (t != asked) { asked = t; own = OwnTheme.picture(path); }
        return own != null ? own : path;
    }
    public boolean getPreventRTLFlipFlag() { return (flags & 1) == 0; }
    public static int getNumBytesPerPixel(int f) { return f == 0 ? 1 : f == 4 ? 2 : f == 2 ? 3 : 4; }
    public String toString() { return path; }
    public int hashCode() { return path != null ? path.hashCode() : super.hashCode(); }
    public boolean equals(Object o) { return o instanceof HMIImage && (path == null ? ((HMIImage) o).path == null : path.equals(((HMIImage) o).path)); }
}
