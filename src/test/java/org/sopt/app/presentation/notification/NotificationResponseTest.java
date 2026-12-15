package org.sopt.app.presentation.notification;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.sopt.app.domain.entity.Notification;
import org.sopt.app.domain.enums.NotificationCategory;
import org.sopt.app.domain.enums.NotificationType;
import org.sopt.app.presentation.notification.NotificationResponse.NotificationDetail;
import org.sopt.app.presentation.notification.NotificationResponse.NotificationSimple;

class NotificationResponseTest {

    private Notification notification(NotificationCategory category, Long noticeId) {
        return Notification.builder()
                .userId(1001L)
                .notificationId("notification-7001")
                .title("12월 총회 안내")
                .content("12월 총회 일정을 안내드립니다.")
                .type(NotificationType.SEND)
                .category(category)
                .noticeId(noticeId)
                .isRead(false)
                .build();
    }

    @Nested
    @DisplayName("알림 목록")
    class NotificationList {

        @Nested
        @DisplayName("목록에 공지 id를 내려준다")
        class ExposeNoticeId {

            @Test
            @DisplayName("SUCCESS_일반 알림이면 공지 id는 null이고 나머지 필드는 그대로다")
            void exposesNullNoticeIdForGeneralNotification() {
                // given
                Notification notification = notification(NotificationCategory.NOTICE, null);

                // when
                NotificationSimple response = NotificationSimple.of(notification);

                // then
                assertThat(response.getNoticeId()).isNull();
                assertThat(response.getNotificationId()).isEqualTo("notification-7001");
                assertThat(response.getUserId()).isEqualTo(1001L);
                assertThat(response.getTitle()).isEqualTo("12월 총회 안내");
                assertThat(response.getCategory()).isEqualTo("NOTICE");
                assertThat(response.getIsRead()).isFalse();
            }
        }
    }

    @Nested
    @DisplayName("알림 상세")
    class NotificationDetailView {

        @Nested
        @DisplayName("상세에 공지 id를 내려준다")
        class ExposeNoticeId {

            @Test
            @DisplayName("SUCCESS_공식 공지면 공지 id를 그대로 내려준다")
            void exposesNoticeIdForOfficialNotice() {
                // given
                Notification notification = notification(NotificationCategory.OFFICIAL_NOTICE, 4242L);

                // when
                NotificationDetail response = NotificationDetail.of(notification);

                // then
                assertThat(response.getNoticeId()).isEqualTo(4242L);
            }

            @Test
            @DisplayName("SUCCESS_일반 알림이면 공지 id는 null이다")
            void exposesNullNoticeIdForGeneralNotification() {
                // given
                Notification notification = notification(NotificationCategory.NOTICE, null);

                // when
                NotificationDetail response = NotificationDetail.of(notification);

                // then
                assertThat(response.getNoticeId()).isNull();
            }
        }
    }
}
