package dev.shipsafe.core.auth;

import dev.shipsafe.core.common.TooManyRequestsException;
import dev.shipsafe.core.common.UnauthorizedException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * One-time codes live in Redis for 5 minutes. We store only the hash of the code.
 * Limits: 3 codes per email per 10 minutes, 5 wrong guesses per code.
 */
@Service
public class OtpService {

    static final Duration CODE_TTL = Duration.ofMinutes(5);
    static final Duration SEND_WINDOW = Duration.ofMinutes(10);
    static final int MAX_SENDS = 3;
    static final int MAX_TRIES = 5;

    private final SecureRandom random = new SecureRandom();
    private final StringRedisTemplate redis;
    private final JavaMailSender mailSender;
    private final String from;

    public OtpService(StringRedisTemplate redis, JavaMailSender mailSender,
                      @Value("${shipsafe.mail.from}") String from) {
        this.redis = redis;
        this.mailSender = mailSender;
        this.from = from;
    }

    public void sendCode(String email) {
        String sentKey = "otp:sent:" + email;
        Long sent = redis.opsForValue().increment(sentKey);
        if (sent != null && sent == 1) {
            redis.expire(sentKey, SEND_WINDOW);
        }
        if (sent != null && sent > MAX_SENDS) {
            throw new TooManyRequestsException("Too many codes requested. Try again in a few minutes.");
        }

        String code = String.format("%06d", random.nextInt(1_000_000));
        redis.opsForValue().set("otp:code:" + email, hash(code), CODE_TTL);
        redis.delete("otp:tries:" + email);

        SimpleMailMessage mail = new SimpleMailMessage();
        mail.setFrom(from);
        mail.setTo(email);
        mail.setSubject("Your ShipSafe login code");
        mail.setText("Your login code is " + code + ". It expires in 5 minutes.");
        mailSender.send(mail);
    }

    public void verifyCode(String email, String code) {
        String triesKey = "otp:tries:" + email;
        Long tries = redis.opsForValue().increment(triesKey);
        if (tries != null && tries == 1) {
            redis.expire(triesKey, CODE_TTL);
        }
        if (tries != null && tries > MAX_TRIES) {
            throw new TooManyRequestsException("Too many wrong codes. Request a new code.");
        }

        String stored = redis.opsForValue().get("otp:code:" + email);
        boolean matches = stored != null
                && MessageDigest.isEqual(stored.getBytes(StandardCharsets.UTF_8), hash(code).getBytes(StandardCharsets.UTF_8));
        if (!matches) {
            throw new UnauthorizedException("Invalid or expired code");
        }
        redis.delete(List.of("otp:code:" + email, triesKey));
    }

    static String hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
