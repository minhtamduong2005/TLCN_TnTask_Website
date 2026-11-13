package com.tntask.modules.meeting.service;

import com.tntask.config.JaaSProperties;
import com.tntask.modules.auth.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JaaSTokenServiceTest {

    private static final String APP_ID = "vpaas-magic-cookie-abc";
    private static final String KID = APP_ID + "/123456";

    private KeyPair keyPair;
    private String pem;

    @BeforeEach
    void setUp() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keyPair = generator.generateKeyPair();
        String body = Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(keyPair.getPrivate().getEncoded());
        pem = "-----BEGIN PRIVATE KEY-----\n" + body + "\n-----END PRIVATE KEY-----";
    }

    private JaaSTokenService service(String appId, String kid, String privateKey) {
        JaaSProperties props = new JaaSProperties();
        props.setAppId(appId);
        props.setKid(kid);
        props.setPrivateKey(privateKey);
        JaaSTokenService service = new JaaSTokenService(props);
        service.init();
        return service;
    }

    @Test
    void init_NoAppId_Disabled() {
        JaaSTokenService service = service("", "", "");
        assertFalse(service.isEnabled());
    }

    @Test
    void init_AppIdWithoutKey_Fails() {
        assertThrows(IllegalStateException.class, () -> service(APP_ID, "", pem));
    }

    @Test
    void init_EscapedNewlines_Accepted() {
        String escaped = "  " + pem.replace("\n", "\\r\\n") + " \r\n";
        JaaSTokenService service = service(APP_ID, KID, escaped);
        assertTrue(service.isEnabled());
    }

    @Test
    void init_Pkcs1Key_FailsWithHint() {
        String pkcs1 = pem.replace("BEGIN PRIVATE KEY", "BEGIN RSA PRIVATE KEY")
                .replace("END PRIVATE KEY", "END RSA PRIVATE KEY");
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> service(APP_ID, KID, pkcs1));
        assertTrue(ex.getMessage().contains("pkcs8"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void createToken_HasJaaSClaims() {
        JaaSTokenService service = service(APP_ID, KID, pem);
        User user = User.builder().email("a@tntask.com").fullName("Nguyễn A").build();
        user.setId(UUID.randomUUID());

        String token = service.createToken("tntask-abc", user, true);
        Jws<Claims> jws = Jwts.parser().verifyWith(keyPair.getPublic()).build().parseSignedClaims(token);
        Claims claims = jws.getPayload();

        assertEquals(KID, jws.getHeader().getKeyId());
        assertEquals("RS256", jws.getHeader().getAlgorithm());
        assertTrue(claims.getAudience().contains("jitsi"));
        // JaaS so khớp aud dạng chuỗi, không phải mảng
        String payloadJson = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]));
        assertTrue(payloadJson.contains("\"aud\":\"jitsi\""), payloadJson);
        assertEquals("chat", claims.getIssuer());
        assertEquals(APP_ID, claims.getSubject());
        assertEquals("tntask-abc", claims.get("room", String.class));
        long lifetimeSeconds = (claims.getExpiration().getTime() - claims.getNotBefore().getTime()) / 1000;
        assertTrue(Math.abs(lifetimeSeconds - (2 * 3600 + 10)) <= 2);

        Map<String, Object> context = claims.get("context", Map.class);
        Map<String, Object> ctxUser = (Map<String, Object>) context.get("user");
        assertEquals("true", ctxUser.get("moderator"));
        assertEquals(user.getId().toString(), ctxUser.get("id"));
        assertEquals("Nguyễn A", ctxUser.get("name"));
        assertEquals("a@tntask.com", ctxUser.get("email"));

        String memberToken = service.createToken("tntask-abc", user, false);
        Map<String, Object> memberCtx = Jwts.parser().verifyWith(keyPair.getPublic()).build()
                .parseSignedClaims(memberToken).getPayload().get("context", Map.class);
        assertEquals("false", ((Map<String, Object>) memberCtx.get("user")).get("moderator"));
    }
}
