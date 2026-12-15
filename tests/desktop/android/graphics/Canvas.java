package android.graphics;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/** The part of Android's Canvas the apps draw with, on Java2D, to see the screens on a desktop. */
public class Canvas {
    private final Graphics2D g;
    private final List<Object[]> stack = new ArrayList<Object[]>();

    public Canvas(Graphics2D g) {
        this.g = g;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }

    public Canvas(Bitmap b) { this(b.image.createGraphics()); }

    public void save() { stack.add(new Object[]{g.getTransform(), g.getClip()}); }
    public void restore() {
        Object[] s = stack.remove(stack.size() - 1);
        g.setTransform((AffineTransform) s[0]);
        g.setClip((java.awt.Shape) s[1]);
    }
    public void translate(float x, float y) { g.translate(x, y); }
    public void scale(float x, float y) { g.scale(x, y); }
    public void rotate(float degrees) { g.rotate(Math.toRadians(degrees)); }
    public void clipRect(float l, float t, float r, float b) { g.clip(new Rectangle2D.Float(l, t, r - l, b - t)); }

    /** only used to clear the overlay, which here sits on a picture standing in for the live view */
    public void drawColor(int colour, PorterDuff.Mode mode) {}
    public void drawColor(int colour) {
        AffineTransform t = g.getTransform();
        g.setTransform(new AffineTransform());
        g.setComposite(AlphaComposite.SrcOver);
        g.setPaint(new java.awt.Color(colour, true));
        java.awt.Rectangle r = g.getDeviceConfiguration().getBounds();
        g.fillRect(0, 0, Math.max(r.width, 10000), Math.max(r.height, 10000));
        g.setTransform(t);
    }

    private void paint(Paint p) {
        g.setComposite(AlphaComposite.SrcOver);
        g.setPaint(p.shader != null ? p.shader.paint : new java.awt.Color(p.colour, true));
        int cap = p.cap == Paint.Cap.ROUND ? BasicStroke.CAP_ROUND : p.cap == Paint.Cap.SQUARE ? BasicStroke.CAP_SQUARE : BasicStroke.CAP_BUTT;
        g.setStroke(new BasicStroke(p.stroke, cap, BasicStroke.JOIN_ROUND));
    }
    private void shape(java.awt.Shape s, Paint p) {
        paint(p);
        if (p.style == Paint.Style.STROKE) g.draw(s); else g.fill(s);
    }
    public void drawRect(float l, float t, float r, float b, Paint p) {
        if (r > l && b > t) shape(new Rectangle2D.Float(l, t, r - l, b - t), p);
    }
    public void drawRoundRect(RectF r, float rx, float ry, Paint p) {
        shape(new RoundRectangle2D.Float(r.left, r.top, r.right - r.left, r.bottom - r.top, rx * 2, ry * 2), p);
    }
    public void drawOval(RectF r, Paint p) { shape(new Ellipse2D.Float(r.left, r.top, r.right - r.left, r.bottom - r.top), p); }
    public void drawCircle(float x, float y, float radius, Paint p) {
        shape(new Ellipse2D.Float(x - radius, y - radius, radius * 2, radius * 2), p);
    }
    public void drawArc(RectF r, float start, float sweep, boolean centre, Paint p) {
        shape(new Arc2D.Float(r.left, r.top, r.right - r.left, r.bottom - r.top, -start, -sweep,
                centre ? Arc2D.PIE : Arc2D.OPEN), p);
    }
    public void drawLine(float x1, float y1, float x2, float y2, Paint p) {
        paint(p);
        g.draw(new Line2D.Float(x1, y1, x2, y2));
    }
    public void drawPath(Path path, Paint p) { shape(path.path, p); }
    public void drawText(String s, float x, float y, Paint p) {
        paint(p);
        g.setFont(p.font());
        float w = p.measureText(s);
        float dx = p.align == Paint.Align.CENTER ? -w / 2 : p.align == Paint.Align.RIGHT ? -w : 0;
        g.drawString(s, x + dx, y);
    }
    public void drawBitmap(Bitmap b, Rect src, RectF dst, Paint p) {
        AffineTransform at = new AffineTransform();
        at.translate(dst.left, dst.top);
        at.scale((dst.right - dst.left) / (src.right - src.left), (dst.bottom - dst.top) / (src.bottom - src.top));
        at.translate(-src.left, -src.top);
        java.awt.Shape clip = g.getClip();
        g.clip(new Rectangle2D.Float(dst.left, dst.top, dst.right - dst.left, dst.bottom - dst.top));
        g.setComposite(AlphaComposite.SrcOver);
        g.drawImage(b.image, at, null);
        g.setClip(clip);
    }
}
