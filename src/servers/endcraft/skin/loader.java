package servers.endcraft.skin;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.SoftReference;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import javax.imageio.ImageIO;

public final class loader {

    public static final class SkinEntry {
        final URI url;
        final URI avatarUrl;
        volatile SoftReference<Optional<BufferedImage>> imageRef = new SoftReference<>(null);
        volatile SoftReference<Optional<BufferedImage>> avatarRef = new SoftReference<>(null);

        public SkinEntry(URI url) {
            this(url, null);
        }

        public SkinEntry(URI url, URI avatarUrl) {
            this.url = url;
            this.avatarUrl = avatarUrl;
        }

        public synchronized BufferedImage getFullImage() {
            Optional<BufferedImage> image = imageRef.get();
            if (image == null) {
                image = Optional.ofNullable(downloadSkin(url));
                imageRef = new SoftReference<>(image);
            }
            return image.orElse(null);
        }

        public synchronized BufferedImage getHeadImage() {
            Optional<BufferedImage> avatar = avatarRef.get();
            if (avatar == null) {
                if (avatarUrl != null) {
                    avatar = Optional.ofNullable(downloadSkin(avatarUrl));
                } else {
                    BufferedImage full = getFullImage();
                    if (full == null) return null;
                    avatar = Optional.of(sumBufferedImage(
                            getHeadFromSkinImage(full), getHeadLayerFromSkinImage(full)));
                }
                avatarRef = new SoftReference<>(avatar);
            }
            return avatar.orElse(null);
        }
    }

    private final Map<String, SkinEntry> map = new ConcurrentHashMap<>();

    public void addSkin(String key, URI url) {
        map.put(key, new SkinEntry(url));
    }

    public void addOrReplaceSkin(String key, URI url) {
        SkinEntry entry = map.get(key);
        map.put(key, entry == null ? new SkinEntry(url) : new SkinEntry(url, entry.avatarUrl));
    }

    public void addSkinWithAvatar(String key, URI url, URI avatarUrl) {
        map.put(key, new SkinEntry(url, avatarUrl));
    }

    public BufferedImage getSkin(String key) {
        SkinEntry entry = map.get(key);
        return entry == null ? null : entry.getFullImage();
    }

    public BufferedImage getSkinHead(String key) {
        SkinEntry entry = map.get(key);
        return entry == null ? null : entry.getHeadImage();
    }

    public BufferedImage getScaledSkin(String key, int width, int height) {
        return scaleImage(getSkin(key), width, height);
    }

    public BufferedImage getScaledSkinHead(String key, int width, int height) {
        return scaleImage(getSkinHead(key), width, height);
    }

    public static BufferedImage downloadSkin(URI uri) {
        if (uri == null) return null;
        HttpURLConnection connection = null;
        try {
            URL url = uri.toURL();
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/45.0.2454.85 Safari/537.36");
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(10000);
            connection.setInstanceFollowRedirects(true);
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) return null;
            try (InputStream input = connection.getInputStream()) {
                return ImageIO.read(input);
            }
        } catch (IOException e) {
            return null;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    public static BufferedImage readTexture(byte[] png, boolean cloak) throws IOException {
        try (InputStream input = new ByteArrayInputStream(png)) {
            return readTexture(input, cloak);
        }
    }

    public static BufferedImage readTexture(InputStream input, boolean cloak) throws IOException {
        BufferedImage image = ImageIO.read(input);
        if (image == null) throw new IOException("Not a PNG texture");
        if (!isValidTextureBounds(image.getWidth(), image.getHeight(), cloak)) {
            throw new IOException(String.format("Invalid texture bounds: %dx%d", image.getWidth(), image.getHeight()));
        }
        return image;
    }

    public static boolean isValidTextureBounds(int width, int height, boolean cloak) {
        return width % 64 == 0 && (height * 2 == width || !cloak && height == width) && width <= 1024
                || cloak && width % 22 == 0 && height % 17 == 0 && width / 22 == height / 17;
    }

    public static BufferedImage getHeadFromSkinImage(BufferedImage image) {
        int scale = image.getWidth() / 64;
        int size = 8 * scale;
        return image.getSubimage(size, size, size, size);
    }

    public static BufferedImage getHeadLayerFromSkinImage(BufferedImage image) {
        int scale = image.getWidth() / 64;
        int size = 8 * scale;
        return image.getSubimage(40 * scale, 8 * scale, size, size);
    }

    public static BufferedImage sumBufferedImage(BufferedImage base, BufferedImage overlay) {
        int width = Math.max(base.getWidth(), overlay.getWidth());
        int height = Math.max(base.getHeight(), overlay.getHeight());
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = result.createGraphics();
        Color oldColor = graphics.getColor();
        graphics.setPaint(Color.WHITE);
        graphics.fillRect(0, 0, width, height);
        graphics.setColor(oldColor);
        graphics.drawImage(base, null, 0, 0);
        graphics.drawImage(overlay, null, 0, 0);
        graphics.dispose();
        return result;
    }

    public static BufferedImage scaleImage(BufferedImage image, int width, int height) {
        if (image == null) return null;
        Image scaled = image.getScaledInstance(width, height, Image.SCALE_SMOOTH);
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = result.createGraphics();
        graphics.drawImage(scaled, 0, 0, null);
        graphics.dispose();
        return result;
    }

    public static byte[] toPngBytes(BufferedImage image) throws IOException {
        java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }
}
