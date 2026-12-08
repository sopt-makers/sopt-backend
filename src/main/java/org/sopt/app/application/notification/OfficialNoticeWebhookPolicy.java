package org.sopt.app.application.notification;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import org.sopt.app.common.exception.NotFoundException;
import org.sopt.app.common.exception.UnauthorizedException;
import org.sopt.app.common.response.ErrorCode;
import org.sopt.app.domain.enums.NotificationCategory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class OfficialNoticeWebhookPolicy {

    public static final String API_KEY_HEADER = "apiKey";

    private final byte[] apiKey;
    private final LocalDateTime trustedSince;

    public OfficialNoticeWebhookPolicy(
            @Value("${internal.official-notice.webhook-api-key:}") String apiKey,
            @Value("${internal.official-notice.trusted-since:}") String trustedSince
    ) {
        if (apiKey.isBlank() != trustedSince.isBlank()) {
            throw new IllegalArgumentException("Configure both official notice webhook settings together");
        }
        this.apiKey = apiKey.getBytes(StandardCharsets.UTF_8);
        this.trustedSince = trustedSince.isBlank() ? null : LocalDateTime.parse(trustedSince);
    }

    public void verify(NotificationCategory category, String requestApiKey) {
        if (trustedSince == null || category != NotificationCategory.OFFICIAL_NOTICE) {
            return;
        }
        if (requestApiKey == null || !MessageDigest.isEqual(apiKey, requestApiKey.getBytes(StandardCharsets.UTF_8))) {
            throw new UnauthorizedException(ErrorCode.INVALID_INTERNAL_API_KEY);
        }
    }

    public LocalDateTime requireTrustedSince() {
        if (trustedSince == null) {
            throw new NotFoundException(ErrorCode.NOTIFICATION_NOT_FOUND);
        }
        return trustedSince;
    }
}
