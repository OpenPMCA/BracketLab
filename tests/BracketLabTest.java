package org.openpmca.bracketlab;

import android.graphics.Canvas;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;

/** Host checks, no test library: run with test.sh. */
public class BracketLabTest {
    private static int checks;

    private static void check(boolean ok, String what) {
        checks++;
        if (!ok) throw new AssertionError(what);
    }

    public static void main(String[] args) {
        bracket();
        screens();
        System.out.println("OK " + checks + " checks");
    }

    private static void bracket() {
        Bracket b = new Bracket();
        check(b.frameCount() == 5 && b.stepThirds() == 3, "default 5 frames at 1 EV");
        check(Arrays.equals(b.offsets(), new int[]{0, -3, 3, -6, 6}), "centre first");
        b.order = 1;
        check(Arrays.equals(b.offsets(), new int[]{-6, -3, 0, 3, 6}), "dark to bright");
        b.order = 2;
        check(Arrays.equals(b.offsets(), new int[]{6, 3, 0, -3, -6}), "bright to dark");
        check(Arrays.equals(b.sorted(), new int[]{-6, -3, 0, 3, 6}), "drawn dark to bright");
        for (int f = 0; f < Bracket.FRAMES.length; f++)
            for (int s = 0; s < Bracket.STEPS.length; s++)
                for (int o = 0; o < Bracket.ORDERS.length; o++) {
                    b.frames = f; b.step = s; b.order = o;
                    int[] got = b.offsets().clone();
                    Arrays.sort(got);
                    check(Arrays.equals(got, b.sorted()), "every order shoots every frame once");
                    check(b.span() == (b.frameCount() - 1) / 2 * b.stepThirds(), "span");
                }
        b = new Bracket();
        b.change(Bracket.SETTING_FRAMES, -2);
        check(b.frameCount() == 9, "frames wrap round");
        b.step = 6;
        check(b.span() == 36 && !b.fits(9), "9 frames at 3 EV is beyond +-3");
        b.method = Bracket.SHUTTER;
        check(b.fits(9), "shutter reaches further");
        check(Bracket.signed(-4).equals("\u22121.3") && Bracket.signed(6).equals("+2") && Bracket.signed(0).equals("0"), "signed");
        check(Bracket.stops(1).equals("0.3") && Bracket.stops(2).equals("0.7"), "thirds");
        b.timer = 2;
        Bracket again = Bracket.load(b.save());
        check(again.save().equals(b.save()), "saved and loaded");
        check(Bracket.load("garbage").save().equals(new Bracket().save()), "bad saves fall back");
        check(Brackets.expose(0xff808080, 1) == 0xff808080, "no change at 0");
        check((Brackets.expose(0xff808080, 2) & 0xff) > 0x80 && (Brackets.expose(0xff808080, 0.5f) & 0xff) < 0x80, "brighter, darker");
        check(Brackets.expose(0xffffffff, 4) == 0xffffffff, "white clips");
    }

    private static void screens() {
        Graphics2D g = new BufferedImage(854, Brackets.H, BufferedImage.TYPE_INT_RGB).createGraphics();
        Canvas c = new Canvas(g);
        for (int width : new int[]{640, 854}) {
            Brackets ui = new Brackets();
            ui.width = width;
            long t = 1000;
            for (int s = 0; s < 5; s++) { ui.right(t); ui.change(1, t); for (int k = 0; k < 20; k++) ui.draw(c, t += 16); }
            check(ui.setting == 4, "last setting");
            ui.bracket = new Bracket();
            ui.bracket.timer = 1;
            check(ui.start(t) && ui.state == Brackets.COUNTDOWN, "timer first");
            for (int k = 0; k < 200; k++) ui.draw(c, t += 16);
            check(ui.state == Brackets.RUNNING, "then running");
            int[] order = ui.bracket.offsets();
            for (int i = 0; i < order.length; i++) {
                check(ui.next() == order[i], "next frame " + i);
                ui.took(t);
                for (int k = 0; k < 10; k++) ui.draw(c, t += 16);
            }
            check(ui.state == Brackets.DONE, "done after the last frame");
            for (int k = 0; k < 120; k++) ui.draw(c, t += 16);
            check(ui.state == Brackets.SETUP, "back to setup");
            ui.bracket.frames = 3; ui.bracket.step = 6;
            check(!ui.start(t), "will not start beyond the camera's range");
            check(!ui.back(t), "menu exits from setup");
        }
        g.dispose();
    }
}
