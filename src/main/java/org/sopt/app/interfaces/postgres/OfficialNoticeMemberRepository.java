package org.sopt.app.interfaces.postgres;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class OfficialNoticeMemberRepository {

    private static final String FIND_RECIPIENTS = """
            SELECT member.user_id, member.is_read
            FROM %1$s.official_notice_member_statuses member
            WHERE member.notice_id = ?
              AND EXISTS (
                  SELECT 1 FROM %1$s.official_notice_member_statuses requester
                  WHERE requester.notice_id = member.notice_id AND requester.user_id = ?
              )
            """;

    private final JdbcTemplate jdbcTemplate;
    private final String findRecipients;

    public OfficialNoticeMemberRepository(
            JdbcTemplate jdbcTemplate, @Value("${spring.jpa.properties.hibernate.default_schema}") String schema
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.findRecipients = FIND_RECIPIENTS.formatted("\"" + schema.replace("\"", "\"\"") + "\"");
    }

    public List<NoticeRecipientStatus> findNoticeRecipientStatuses(Long noticeId, Long requesterId) {
        return jdbcTemplate.query(findRecipients,
                (rs, row) -> new NoticeRecipientStatus(rs.getLong("user_id"), rs.getBoolean("is_read")),
                noticeId, requesterId);
    }

    public record NoticeRecipientStatus(Long userId, boolean read) {
    }
}
