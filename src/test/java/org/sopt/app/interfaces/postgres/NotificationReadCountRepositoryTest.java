package org.sopt.app.interfaces.postgres;

import static org.assertj.core.api.Assertions.assertThat;
import static org.sopt.app.domain.enums.NotificationCategory.NOTICE;
import static org.sopt.app.domain.enums.NotificationCategory.OFFICIAL_NOTICE;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.sopt.app.domain.entity.Notification;
import org.sopt.app.domain.enums.NotificationCategory;
import org.sopt.app.domain.enums.NotificationType;
import org.sopt.app.support.IntegrationTestSupport;
import org.springframework.beans.factory.annotation.Autowired;

class NotificationReadCountRepositoryTest extends IntegrationTestSupport {

    private static final long NOTICE_ID = -42L;

    @Autowired
    private NotificationRepository notificationRepository;

    @Test
    void countsEachReadUserOnceAndMatchesTheMemberList() {
        notificationRepository.saveAllAndFlush(List.of(
                notification(1L, NOTICE_ID, OFFICIAL_NOTICE, true),
                notification(1L, NOTICE_ID, OFFICIAL_NOTICE, true),
                notification(1L, NOTICE_ID, OFFICIAL_NOTICE, false),
                notification(2L, NOTICE_ID, OFFICIAL_NOTICE, true),
                notification(3L, NOTICE_ID, OFFICIAL_NOTICE, false),
                notification(4L, NOTICE_ID + 1, OFFICIAL_NOTICE, true),
                notification(5L, NOTICE_ID, NOTICE, true),
                notification(6L, null, OFFICIAL_NOTICE, true)));

        long readCount = notificationRepository.countReadNoticeMembers(NOTICE_ID, OFFICIAL_NOTICE);
        long memberListReadCount = notificationRepository.findNoticeRecipientStatuses(NOTICE_ID, OFFICIAL_NOTICE)
                .stream().filter(member -> member.getReadCount() > 0).count();

        assertThat(readCount).isEqualTo(2L).isEqualTo(memberListReadCount);
    }

    @Test
    void returnsZeroWhenNobodyHasReadTheNotice() {
        notificationRepository.saveAllAndFlush(List.of(
                notification(1L, NOTICE_ID, OFFICIAL_NOTICE, false),
                notification(2L, NOTICE_ID, OFFICIAL_NOTICE, false)));

        assertThat(notificationRepository.countReadNoticeMembers(NOTICE_ID, OFFICIAL_NOTICE)).isZero();
    }

    @Test
    void returnsZeroWhenTheNoticeHasNoNotifications() {
        assertThat(notificationRepository.countReadNoticeMembers(NOTICE_ID, OFFICIAL_NOTICE)).isZero();
    }

    private Notification notification(Long userId, Long noticeId, NotificationCategory category, boolean isRead) {
        return Notification.builder()
                .notificationId(UUID.randomUUID().toString())
                .userId(userId)
                .noticeId(noticeId)
                .title("공식 공지")
                .type(NotificationType.SEND)
                .category(category)
                .isRead(isRead)
                .build();
    }
}
