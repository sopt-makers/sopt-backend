package org.sopt.app.application.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.sopt.app.domain.enums.NotificationCategory.NEWS;
import static org.sopt.app.domain.enums.NotificationCategory.OFFICIAL_NOTICE;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.sopt.app.common.exception.NotFoundException;
import org.sopt.app.common.exception.UnauthorizedException;

class OfficialNoticeWebhookPolicyTest {

    @Test
    void keepsLegacyCallbacksAndDisablesLookupWhenNotConfigured() {
        var policy = new OfficialNoticeWebhookPolicy("", "");

        assertThatCode(() -> policy.verify(OFFICIAL_NOTICE, null)).doesNotThrowAnyException();
        assertThatThrownBy(policy::requireTrustedSince).isInstanceOf(NotFoundException.class);
    }

    @Test
    void requiresTheSharedKeyOnlyForOfficialNoticeCallbacks() {
        var policy = new OfficialNoticeWebhookPolicy("test-key", "2026-12-07T12:00:00");

        assertThatThrownBy(() -> policy.verify(OFFICIAL_NOTICE, null)).isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> policy.verify(OFFICIAL_NOTICE, "wrong")).isInstanceOf(UnauthorizedException.class);
        assertThatCode(() -> policy.verify(OFFICIAL_NOTICE, "test-key")).doesNotThrowAnyException();
        assertThatCode(() -> policy.verify(NEWS, null)).doesNotThrowAnyException();
        assertThat(policy.requireTrustedSince()).isEqualTo(LocalDateTime.of(2026, 12, 7, 12, 0));
    }

    @Test
    void rejectsIncompleteConfiguration() {
        assertThatThrownBy(() -> new OfficialNoticeWebhookPolicy("", "2026-12-07T12:00:00"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OfficialNoticeWebhookPolicy("test-key", ""))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
