// Generate the TV banner from the launcher icon with java tools/Build-Brand.java (JDK 17+).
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
        BufferedImage icon = ImageIO.read(OUT.resolve("icon.png").toFile());
        if (icon == null || icon.getWidth() != 512 || icon.getHeight() != 512) {
            throw new IllegalArgumentException("Expected a 512 x 512 icon.png");
        }
        int width = 960, height = 540;
        BufferedImage image = new BufferedImage(width * SCALE, height * SCALE, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.scale(SCALE, SCALE);
        banner(g, icon);
        g.dispose();
        BufferedImage output = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D downsample = output.createGraphics();
        downsample.drawImage(image.getScaledInstance(width, height, Image.SCALE_AREA_AVERAGING), 0, 0, null);
        downsample.dispose();
        ImageIO.write(output, "png", OUT.resolve("banner.png").toFile());
    }

    private static void glow(Graphics2D g, int x, int y, int radius, int argb) {
        g.setPaint(new RadialGradientPaint(x, y, radius, new float[]{0, 1},
                new Color[]{new Color(argb, true), new Color(argb & 0xffffff, true)}));
        g.fillRect(x - radius, y - radius, radius * 2, radius * 2);
    }

    private static void banner(Graphics2D g, BufferedImage icon) {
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
            g.draw(new Ellipse2D.Float(247 - radius, 270 - radius, 2 * radius, 2 * radius));
        }
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(icon, 107, 130, 280, 280, null);

        // Keep both words at the same optical size on a small TV launcher tile.
        Font font = new Font("Segoe UI", Font.BOLD, 128);
        g.setColor(new Color(0xf4f9ff));
        drawWord(g, font, "Audio", 453, 208);
        drawWord(g, font, "Switch", 453, 332);
    }

    private static void drawWord(Graphics2D g, Font font, String word, int left, int centerY) {
        TextLayout title = new TextLayout(word, font, g.getFontRenderContext());
        Rectangle2D bounds = title.getBounds();
        title.draw(g, (float)(left - bounds.getX()), (float)(centerY - bounds.getCenterY()));
    }
}
