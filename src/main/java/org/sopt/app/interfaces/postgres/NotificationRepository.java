package org.sopt.app.interfaces.postgres;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.sopt.app.domain.entity.Notification;
import org.sopt.app.domain.enums.NotificationCategory;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findAllByUserIdAndCategoryIn(Long userId, Collection<NotificationCategory> categories);

    List<Notification> findAllByUserId(Long userId, Pageable pageable);

    List<Notification> findAllByUserIdAndCategory(Long userId, Pageable pageable, NotificationCategory category);

    boolean existsByUserIdAndIsReadFalse(Long userId);

    Optional<Notification> findByNotificationIdAndUserId(String notificationId, Long userId);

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

    @Query("DELETE FROM Notification n WHERE n.userId = :userId")
    void deleteByUserIdInQuery(@Param("userId") Long userId);

    interface NoticeRecipientStatus {
        Long getUserId();
        long getReadCount();
    }
}
