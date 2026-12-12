package org.sopt.app.application.notification;

import static org.sopt.app.domain.enums.NotificationCategory.OFFICIAL_NOTICE;

import java.text.Collator;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.sopt.app.application.platform.PlatformService;
import org.sopt.app.application.platform.dto.PlatformUserInfoResponse;
import org.sopt.app.common.exception.BadRequestException;
import org.sopt.app.common.exception.NotFoundException;
import org.sopt.app.common.response.ErrorCode;
import org.sopt.app.interfaces.postgres.OfficialNoticeMemberRepository;
import org.sopt.app.interfaces.postgres.OfficialNoticeMemberRepository.NoticeRecipientStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;

@Service
public class OfficialNoticeMemberService {

    private final OfficialNoticeMemberRepository officialNoticeMemberRepository;
    private final OperationOfficialNoticeClient operationOfficialNoticeClient;
    private final PlatformService platformService;
    // Set only after all routes to notification registration are restricted to trusted senders.
    private final @Nullable LocalDateTime trustedIngressSince;

    public OfficialNoticeMemberService(
            OfficialNoticeMemberRepository officialNoticeMemberRepository,
            OperationOfficialNoticeClient operationOfficialNoticeClient,
            PlatformService platformService,
            @Value("${internal.official-notice.trusted-ingress-since:}") String trustedIngressSince
    ) {
        this.officialNoticeMemberRepository = officialNoticeMemberRepository;
        this.operationOfficialNoticeClient = operationOfficialNoticeClient;
        this.platformService = platformService;
        this.trustedIngressSince = trustedIngressSince.isBlank() ? null : LocalDateTime.parse(trustedIngressSince);
    }

    public Members getMembers(Long userId, Long noticeId, String authorization) {
        if (trustedIngressSince == null) {
            throw new NotFoundException(ErrorCode.NOTIFICATION_NOT_FOUND);
        }
        var recipients = officialNoticeMemberRepository.findNoticeRecipientStatuses(
                noticeId, OFFICIAL_NOTICE, userId, trustedIngressSince);
        if (recipients.isEmpty()) {
            throw new NotFoundException(ErrorCode.NOTIFICATION_NOT_FOUND);
        }
        operationOfficialNoticeClient.requireAccessibleNotice(noticeId, authorization);

        var profiles = findProfiles(recipients.stream().map(NoticeRecipientStatus::getUserId).toList());
        List<Member> read = new ArrayList<>();
        List<Member> unread = new ArrayList<>();
        for (var recipient : recipients) {
            var member = Member.of(recipient.getUserId(), profiles.get(recipient.getUserId()));
            (recipient.getReadCount() > 0 ? read : unread).add(member);
        }
        var order = memberOrder(userId);
        read.sort(order);
        unread.sort(order);
        return new Members(List.copyOf(read), List.copyOf(unread));
    }

    private Map<Long, PlatformUserInfoResponse> findProfiles(List<Long> userIds) {
        try {
            return platformService.getPlatformUserInfosResponseSmart(userIds).stream()
                    .collect(Collectors.toMap(profile -> (long) profile.userId(), Function.identity()));
        } catch (BadRequestException exception) {
            if (exception.getErrorCode() != ErrorCode.PLATFORM_USER_NOT_EXISTS) {
                throw exception;
            }
            return Map.of();
        }
    }

    private Comparator<Member> memberOrder(Long userId) {
        return Comparator.<Member, Boolean>comparing(member -> !Objects.equals(member.userId(), userId))
                .thenComparing(member -> !startsWithHangul(member.name()))
                .thenComparing(Member::name, Comparator.nullsLast(Collator.getInstance(Locale.KOREAN)))
                .thenComparing(Member::userId);
    }

    private boolean startsWithHangul(String name) {
        return name != null && !name.isBlank()
                && Character.UnicodeScript.of(name.stripLeading().codePointAt(0)) == Character.UnicodeScript.HANGUL;
    }

    public record Members(List<Member> readMembers, List<Member> unreadMembers) {
    }

    public record Member(Long userId, String name, String profileImage, String part) {

        private static Member of(Long userId, PlatformUserInfoResponse profile) {
            if (profile == null) {
                return new Member(userId, null, null, null);
            }
            var latestActivity = profile.getLatestSoptActivity();
            return new Member(userId, profile.name(), profile.profileImage(),
                    latestActivity == null ? null : latestActivity.part());
        }
    }
}
