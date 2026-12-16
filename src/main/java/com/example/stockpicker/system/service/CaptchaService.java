package com.example.stockpicker.system.service;

import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * 图形验证码：生成 PNG（Base64），默认 2 分钟过期、一次性使用。
 * 生产环境使用 Redis 共享，dev 环境使用内存存储，避免额外安装 Redis。
 */
@Service
public class CaptchaService {

    private static final String KEY_PREFIX = "captcha:";
    // 去掉 0/O、1/I 等易混淆字符
    private static final String CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int WIDTH = 120;
    private static final int HEIGHT = 40;
    private static final int LENGTH = 4;
    private static final Duration TTL = Duration.ofMinutes(2);

    private final SecureRandom random = new SecureRandom();
    private final StringRedisTemplate redis;
    private final boolean memoryEnabled;
    private final ConcurrentMap<String, MemoryCaptcha> memoryStore = new ConcurrentHashMap<>();

    public CaptchaService(StringRedisTemplate redis, Environment environment) {
        this.redis = redis;
        this.memoryEnabled = environment.acceptsProfiles(Profiles.of("dev"));
    }

    private record MemoryCaptcha(String code, long expiresAt) {
    }

    public record Captcha(String captchaId, String image) {
    }

    public Captcha generate() {
        String code = randomCode();
        String id = UUID.randomUUID().toString().replace("-", "");
        if (memoryEnabled) {
            memoryStore.put(KEY_PREFIX + id, new MemoryCaptcha(code, System.currentTimeMillis() + TTL.toMillis()));
        } else {
            redis.opsForValue().set(KEY_PREFIX + id, code, TTL);
        }
        return new Captcha(id, "data:image/png;base64," + render(code));
    }

    /**
     * 校验并消费验证码（一次性使用，忽略大小写）。
     */
    public boolean verify(String captchaId, String input) {
        if (captchaId == null || input == null) {
            return false;
        }
        String key = KEY_PREFIX + captchaId;
        if (memoryEnabled) {
            MemoryCaptcha captcha = memoryStore.remove(key);
            return captcha != null
                    && captcha.expiresAt() >= System.currentTimeMillis()
                    && captcha.code().equalsIgnoreCase(input.trim());
        }
        String code = redis.opsForValue().get(key);
        if (code == null) {
            return false;
        }
        redis.delete(key);
        return code.equalsIgnoreCase(input.trim());
    }

    private String randomCode() {
        StringBuilder sb = new StringBuilder(LENGTH);
        for (int i = 0; i < LENGTH; i++) {
            sb.append(CHARS.charAt(random.nextInt(CHARS.length())));
        }
        return sb.toString();
    }

    private String render(String code) {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(245, 247, 250));
            g.fillRect(0, 0, WIDTH, HEIGHT);
            // 干扰线
            for (int i = 0; i < 6; i++) {
                g.setColor(randomColor(150, 210));
                g.drawLine(random.nextInt(WIDTH), random.nextInt(HEIGHT),
                        random.nextInt(WIDTH), random.nextInt(HEIGHT));
            }
            // 噪点
            for (int i = 0; i < 40; i++) {
                g.setColor(randomColor(150, 220));
                g.fillOval(random.nextInt(WIDTH), random.nextInt(HEIGHT), 2, 2);
            }
            // 字符（带轻微旋转）
            int step = WIDTH / (LENGTH + 1);
            for (int i = 0; i < code.length(); i++) {
                g.setColor(randomColor(20, 120));
                g.setFont(new Font("Arial", Font.BOLD, 26 + random.nextInt(4)));
                double angle = (random.nextDouble() - 0.5) * 0.5;
                int x = step * (i + 1) - 10;
                int y = HEIGHT / 2 + 9;
                g.rotate(angle, x, y);
                g.drawString(String.valueOf(code.charAt(i)), x, y);
                g.rotate(-angle, x, y);
            }
        } finally {
            g.dispose();
        }
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", out);
            return Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (IOException e) {
            throw new IllegalStateException("验证码生成失败", e);
        }
    }

    private Color randomColor(int min, int max) {
        int r = min + random.nextInt(max - min);
        int g = min + random.nextInt(max - min);
        int b = min + random.nextInt(max - min);
        return new Color(r, g, b);
    }
}
