package com.admin.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class CaptchaService {

    private record Entry(String code, long expireAt) {
    }

    private final Map<String, Entry> store = new ConcurrentHashMap<>();

    @Value("${app.captcha.enabled:true}")
    private boolean enabled;

    public Map<String, String> generate() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int a = random.nextInt(1, 10);
        int b = random.nextInt(1, 10);
        boolean plus = a + b <= 18 && random.nextBoolean();
        int result = plus ? a + b : Math.abs(a - b);
        String text = plus ? a + " + " + b + " = ?" : Math.max(a, b) + " - " + Math.min(a, b) + " = ?";

        String uuid = UUID.randomUUID().toString();
        store.put(uuid, new Entry(String.valueOf(result), System.currentTimeMillis() + 5 * 60_000L));
        cleanExpired();
        return Map.of("uuid", uuid, "img", "data:image/png;base64," + draw(text));
    }

    public boolean verify(String uuid, String code) {
        if (!enabled) {
            return true;
        }
        if (uuid == null || code == null) {
            return false;
        }
        Entry entry = store.remove(uuid);
        if (entry == null || entry.expireAt() < System.currentTimeMillis()) {
            return false;
        }
        return entry.code().equals(code.trim());
    }

    public boolean isEnabled() {
        return enabled;
    }

    private void cleanExpired() {
        long now = System.currentTimeMillis();
        store.entrySet().removeIf(e -> e.getValue().expireAt() < now);
    }

    private String draw(String text) {
        int width = 130;
        int height = 44;
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(245, 247, 250));
        g.fillRect(0, 0, width, height);

        ThreadLocalRandom random = ThreadLocalRandom.current();
        g.setStroke(new BasicStroke(1.2f));
        for (int i = 0; i < 5; i++) {
            g.setColor(new Color(random.nextInt(120, 220), random.nextInt(120, 220), random.nextInt(120, 220)));
            g.drawLine(random.nextInt(width), random.nextInt(height), random.nextInt(width), random.nextInt(height));
        }
        for (int i = 0; i < 40; i++) {
            g.setColor(new Color(random.nextInt(100, 230), random.nextInt(100, 230), random.nextInt(100, 230)));
            g.fillOval(random.nextInt(width), random.nextInt(height), 2, 2);
        }

        g.setFont(new Font("Arial", Font.BOLD, 26));
        int x = 8;
        for (char c : text.toCharArray()) {
            g.setColor(new Color(random.nextInt(20, 120), random.nextInt(20, 120), random.nextInt(20, 120)));
            double angle = (random.nextDouble() - 0.5) * 0.35;
            g.rotate(angle, x + 9, height / 2.0);
            g.drawString(String.valueOf(c), x, 30 + random.nextInt(-4, 5));
            g.rotate(-angle, x + 9, height / 2.0);
            x += 26;
        }
        g.dispose();

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", out);
            return Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (Exception e) {
            throw new IllegalStateException("验证码生成失败", e);
        }
    }
}