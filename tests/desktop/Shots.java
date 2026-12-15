package org.openpmca.bracketlab;

import android.graphics.Canvas;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Draws BracketLab's screens on a desktop, over a drawn scene standing in for the live view. */
public class Shots {
    private static final int W = 854;

    /** a park at golden hour with someone in it */
    static BufferedImage scene() {
        BufferedImage i = new BufferedImage(W, Brackets.H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = i.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new GradientPaint(0, 0, new Color(0x6f9fd8), 0, 300, new Color(0xf6c89a)));
        g.fillRect(0, 0, W, Brackets.H);
        g.setColor(new Color(0xfff1c8));
        g.fill(new Ellipse2D.Float(600, 150, 90, 90));
        g.setColor(new Color(0x5f7f5a));
        Path2D.Float hill = new Path2D.Float();
        hill.moveTo(0, 330); hill.curveTo(200, 260, 420, 300, 560, 280); hill.curveTo(700, 260, 800, 300, W, 290);
        hill.lineTo(W, Brackets.H); hill.lineTo(0, Brackets.H); hill.closePath();
        g.fill(hill);
        g.setColor(new Color(0x3e5a3c));
        g.fillRect(0, 380, W, 100);
        g.setColor(new Color(0x2b2724));
        g.fill(new Ellipse2D.Float(330, 150, 80, 92));
        Path2D.Float body = new Path2D.Float();
        body.moveTo(270, 480); body.curveTo(270, 300, 300, 250, 370, 250); body.curveTo(440, 250, 470, 300, 470, 480);
        body.closePath();
        g.setColor(new Color(0xc0533f));
        g.fill(body);
        g.dispose();
        return i;
    }

    private static void save(Brackets b, BufferedImage live, long now, File to) throws Exception {
        BufferedImage out = new BufferedImage(W, Brackets.H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.drawImage(live, 0, 0, null);
        b.draw(new Canvas(g), now);
        g.dispose();
        ImageIO.write(out, "png", to);
    }

    private static void settle(Brackets b, long until) {
        Graphics2D g = new BufferedImage(W, Brackets.H, BufferedImage.TYPE_INT_RGB).createGraphics();
        for (long t = until - 1500; t < until; t += 16) b.draw(new Canvas(g), t);
        g.dispose();
    }

    public static void all(File dir, File icon) throws Exception {
        dir.mkdirs();
        BufferedImage live = scene();
        Brackets b = new Brackets();
        b.width = W;
        b.range = 9;
        long t = 5000;
        settle(b, t);
        save(b, live, t, new File(dir, "setup.png"));
        b.setting = Bracket.SETTING_FRAMES;
        b.change(1, t);
        save(b, live, t + 90, new File(dir, "setup-changing.png"));
        settle(b, t + 1500);
        save(b, live, t + 1500, new File(dir, "setup-seven.png"));
        b.setting = Bracket.SETTING_STEP;
        b.change(2, t + 2000);
        settle(b, t + 3500);
        save(b, live, t + 3500, new File(dir, "setup-beyond.png"));
        b.change(-2, t + 4000);
        b.setting = Bracket.SETTING_TIMER;
        b.change(1, t + 4000);
        settle(b, t + 5000);
        t += 6000;
        b.start(t);
        save(b, live, t + 700, new File(dir, "countdown.png"));
        b.tick(t + 2000);
        b.took(t + 2400);
        b.took(t + 2800);
        b.took(t + 3200);
        save(b, live, t + 3300, new File(dir, "running.png"));
        for (int i = 0; i < 4; i++) b.took(t + 3600 + i * 400);
        save(b, live, t + 5300, new File(dir, "done.png"));

        BufferedImage i = new BufferedImage(48, 48, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = i.createGraphics();
        Canvas c = new Canvas(g);
        Ink ink = new Ink();
        ink.round(c, 2, 2, 46, 46, 12, Brackets.INK);
        int[] f = {-6, -3, 0, 3, 6};
        for (int k = 0; k < 5; k++) {
            int col = Brackets.expose(0xff8a7ad8, (float) Math.pow(2, f[k] / 3.0));
            ink.round(c, 7 + k * 7, 14 + Math.abs(k - 2) * 3, 12 + k * 7, 34 - Math.abs(k - 2) * 3, 2, col);
        }
        g.dispose();
        ImageIO.write(i, "png", icon);
    }
}
