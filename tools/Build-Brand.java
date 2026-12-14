// Run from the project root with java tools/Build-Brand.java (JDK 17+).
import java.awt.*;
import java.awt.font.TextLayout;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import javax.imageio.ImageIO;

class BuildBrand {
    private static final int SCALE = 4;
    private static final Path OUT = Path.of("res", "drawable-nodpi");
    private static final Color CLEAR = new Color(0, true);

    public static void main(String[] args) throws Exception {
        render("icon", 512, 512);
        render("banner", 960, 540);
    }

    private static void render(String name, int width, int height) throws Exception {
        BufferedImage image = new BufferedImage(width * SCALE, height * SCALE, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.scale(SCALE, SCALE);
        if (name.equals("icon")) {
            mark(g);
        } else {
            banner(g);
        }
        g.dispose();
        BufferedImage output = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D downsample = output.createGraphics();
        downsample.drawImage(image.getScaledInstance(width, height, Image.SCALE_AREA_AVERAGING), 0, 0, null);
        downsample.dispose();
        ImageIO.write(output, "png", OUT.resolve(name + ".png").toFile());
    }

    private static void glow(Graphics2D g, int x, int y, int radius, int argb) {
        g.setPaint(new RadialGradientPaint(x, y, radius, new float[]{0, 1},
                new Color[]{new Color(argb, true), new Color(argb & 0xffffff, true)}));
        g.fillRect(x - radius, y - radius, radius * 2, radius * 2);
    }

    private static Shape tile() {
        Path2D.Float p = new Path2D.Float();
        p.moveTo(175, 5);
        p.lineTo(337, 5);
        p.curveTo(466, 5, 507, 46, 507, 175);
        p.lineTo(507, 337);
        p.curveTo(507, 466, 466, 507, 337, 507);
        p.lineTo(175, 507);
        p.curveTo(46, 507, 5, 466, 5, 337);
        p.lineTo(5, 175);
        p.curveTo(5, 46, 46, 5, 175, 5);
        p.closePath();
        return p;
    }

    private static Shape speaker() {
        Path2D.Float p = new Path2D.Float();
        p.moveTo(121, 194);
        p.lineTo(145, 194);
        p.curveTo(154, 194, 161, 191, 170, 184);
        p.lineTo(224, 138);
        p.curveTo(238, 126, 259, 135, 259, 153);
        p.lineTo(259, 359);
        p.curveTo(259, 377, 238, 386, 224, 374);
        p.lineTo(170, 328);
        p.curveTo(161, 321, 154, 318, 145, 318);
        p.lineTo(121, 318);
        p.curveTo(104, 318, 94, 308, 94, 291);
        p.lineTo(94, 221);
        p.curveTo(94, 204, 104, 194, 121, 194);
        p.closePath();
        BasicStroke pen = new BasicStroke(36, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        for (int radius : new int[]{101, 169}) {
            int angle = radius == 101 ? 32 : 40;
            Shape arc = new Arc2D.Float(227 - radius, 256 - radius,
                    radius * 2, radius * 2, -angle, angle * 2, Arc2D.OPEN);
            p.append(pen.createStrokedShape(arc), false);
        }
        return p;
    }

    private static void mark(Graphics2D g) {
        Shape plate = tile();
        g.setPaint(new LinearGradientPaint(74, 2, 444, 510, new float[]{0, .43f, .74f, 1},
                new Color[]{new Color(0x90ffdb), new Color(0x57ecd1), new Color(0x32dcdf), new Color(0x2ab8f3)}));
        g.fill(plate);
        Graphics2D surface = (Graphics2D)g.create();
        surface.clip(plate);
        glow(surface, 72, 64, 330, 0x82dafff5);
        glow(surface, 454, 372, 250, 0x303bceff);
        surface.setPaint(new GradientPaint(0, 8, new Color(0xafffffff, true),
                0, 419, new Color(0x10122c55, true)));
        surface.setStroke(new BasicStroke(6));
        surface.draw(plate);
        surface.dispose();

        Shape glyph = speaker();
        g.translate(0, 3);
        g.setColor(new Color(0x70c9fff6, true));
        g.fill(glyph);
        g.translate(0, -3);
        g.setPaint(new GradientPaint(196, 126, new Color(0x112a41), 291, 360, new Color(0x081527)));
        g.fill(glyph);
    }

    private static void banner(Graphics2D g) {
        g.setColor(new Color(0x0a1220));
        g.fillRect(0, 0, 960, 540);
        glow(g, 193, 258, 475, 0x37219194);
        glow(g, 864, 20, 475, 0x232d6cb3);
        glow(g, 202, 252, 225, 0x1745edd1);

        // Concentric sound waves taper beneath the type.
        g.setStroke(new BasicStroke(1.4f));
        g.setPaint(new GradientPaint(60, 270, new Color(0x2650dece, true),
                512, 270, CLEAR));
        for (int radius : new int[]{171, 211, 254, 300, 349, 401, 456}) {
            g.draw(new Ellipse2D.Float(222 - radius, 270 - radius, 2 * radius, 2 * radius));
        }
        Graphics2D badge = (Graphics2D)g.create();
        badge.translate(102, 150);
        badge.scale(240d / 512, 240d / 512);
        mark(badge);
        badge.dispose();

        Font font = new Font("Segoe UI", Font.BOLD, 150);
        TextLayout title = new TextLayout("Đổi loa", font, g.getFontRenderContext());
        Shape letters = title.getOutline(null);
        Rectangle2D bounds = letters.getBounds2D();
        double factor = 457 / bounds.getWidth();
        g.translate(401, 268);
        g.scale(factor, factor);
        g.translate(-bounds.getX(), -bounds.getCenterY());
        g.setColor(new Color(0xf4f9ff));
        g.fill(letters);
    }
}
