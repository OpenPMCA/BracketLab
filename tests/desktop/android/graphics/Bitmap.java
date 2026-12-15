package android.graphics;

import java.awt.image.BufferedImage;

public class Bitmap {
    public enum Config { RGB_565, ARGB_8888 }
    public enum CompressFormat { JPEG, PNG }
    public final BufferedImage image;
    public Bitmap(BufferedImage image) { this.image = image; }
    public static Bitmap createBitmap(int[] colours, int w, int h, Config config) {
        BufferedImage i = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        i.setRGB(0, 0, w, h, colours, 0, w);
        return new Bitmap(i);
    }
    public static Bitmap createBitmap(int w, int h, Config config) {
        return new Bitmap(new BufferedImage(w, h, config == Config.RGB_565 ? BufferedImage.TYPE_INT_RGB : BufferedImage.TYPE_INT_ARGB));
    }
    public int getWidth() { return image.getWidth(); }
    public int getHeight() { return image.getHeight(); }
    public int getPixel(int x, int y) { return image.getRGB(x, y); }
    public void recycle() {}
}
