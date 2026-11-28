package dev.shipsafe.core.auth;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.shipsafe.core.common.Hashing;
import dev.shipsafe.core.common.TooManyRequestsException;
import dev.shipsafe.core.common.UnauthorizedException;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

class OtpServiceTest {

    StringRedisTemplate redis = mock(StringRedisTemplate.class);
    @SuppressWarnings("unchecked")
    ValueOperations<String, String> ops = mock(ValueOperations.class);
    JavaMailSender mailSender = mock(JavaMailSender.class);
    OtpService service = new OtpService(redis, mailSender, "noreply@shipsafe.local");

    @BeforeEach
    void setUp() {
        when(redis.opsForValue()).thenReturn(ops);
    }

    @Test
    void sendsSixDigitCodeByEmailAndStoresOnlyItsHash() {
        when(ops.increment("otp:sent:a@x.com")).thenReturn(1L);

        service.sendCode("a@x.com");

        ArgumentCaptor<SimpleMailMessage> mail = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mail.capture());
        Matcher m = Pattern.compile("\\d{6}").matcher(mail.getValue().getText());
        assertEquals(true, m.find());
        String code = m.group();

        ArgumentCaptor<String> stored = ArgumentCaptor.forClass(String.class);
        verify(ops).set(eq("otp:code:a@x.com"), stored.capture(), eq(Duration.ofMinutes(5)));
        assertNotEquals(code, stored.getValue());
        assertEquals(Hashing.sha256(code), stored.getValue());
    }

    @Test
    void blocksTheFourthCodeRequestInTenMinutes() {
        when(ops.increment("otp:sent:a@x.com")).thenReturn(4L);

        assertThrows(TooManyRequestsException.class, () -> service.sendCode("a@x.com"));
        verify(mailSender, org.mockito.Mockito.never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void acceptsCorrectCodeAndDeletesIt() {
        when(ops.increment("otp:tries:a@x.com")).thenReturn(1L);
        when(ops.get("otp:code:a@x.com")).thenReturn(Hashing.sha256("123456"));

        assertDoesNotThrow(() -> service.verifyCode("a@x.com", "123456"));
        verify(redis).delete(java.util.List.of("otp:code:a@x.com", "otp:tries:a@x.com"));
    }

    @Test
    void rejectsWrongCode() {
        when(ops.increment("otp:tries:a@x.com")).thenReturn(1L);
        when(ops.get("otp:code:a@x.com")).thenReturn(Hashing.sha256("123456"));

        assertThrows(UnauthorizedException.class, () -> service.verifyCode("a@x.com", "000000"));
    }

    @Test
    void rejectsExpiredCode() {
        when(ops.increment("otp:tries:a@x.com")).thenReturn(1L);
        when(ops.get("otp:code:a@x.com")).thenReturn(null);

        assertThrows(UnauthorizedException.class, () -> service.verifyCode("a@x.com", "123456"));
    }

    @Test
    void blocksAfterFiveWrongGuessesEvenIfCodeIsRight() {
        when(ops.increment("otp:tries:a@x.com")).thenReturn(6L);
        when(ops.get("otp:code:a@x.com")).thenReturn(Hashing.sha256("123456"));

        assertThrows(TooManyRequestsException.class, () -> service.verifyCode("a@x.com", "123456"));
    }
}
