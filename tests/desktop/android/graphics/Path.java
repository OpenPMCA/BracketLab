package android.graphics;

public class Path {
    final java.awt.geom.Path2D.Float path = new java.awt.geom.Path2D.Float();
    public void reset() { path.reset(); }
    public void moveTo(float x, float y) { path.moveTo(x, y); }
    public void lineTo(float x, float y) { path.lineTo(x, y); }
    public void quadTo(float x1, float y1, float x2, float y2) { path.quadTo(x1, y1, x2, y2); }
    public void cubicTo(float x1, float y1, float x2, float y2, float x3, float y3) { path.curveTo(x1, y1, x2, y2, x3, y3); }
    public void close() { path.closePath(); }
}
