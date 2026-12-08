package org.sopt.app.interfaces.postgres;

import java.time.LocalDateTime;
import java.util.List;
import org.sopt.app.domain.entity.Notification;
import org.sopt.app.domain.enums.NotificationCategory;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

public interface OfficialNoticeMemberRepository extends Repository<Notification, Long> {

    @Query("""
        SELECT n.userId AS userId, SUM(CASE WHEN n.isRead = true THEN 1L ELSE 0L END) AS readCount
        FROM Notification n
        WHERE n.noticeId = :noticeId AND n.category = :category AND n.createdAt >= :trustedSince
          AND EXISTS (
              SELECT 1 FROM Notification recipient
              WHERE recipient.noticeId = :noticeId AND recipient.category = :category
                AND recipient.userId = :requesterId AND recipient.createdAt >= :trustedSince
          )
        GROUP BY n.userId
        """)
    List<NoticeRecipientStatus> findNoticeRecipientStatuses(
            @Param("noticeId") Long noticeId, @Param("category") NotificationCategory category,
            @Param("requesterId") Long requesterId, @Param("trustedSince") LocalDateTime trustedSince
    );

    interface NoticeRecipientStatus {
        Long getUserId();
        long getReadCount();
    }
}
