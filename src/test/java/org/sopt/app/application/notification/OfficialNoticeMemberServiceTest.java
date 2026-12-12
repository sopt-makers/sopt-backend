package org.sopt.app.application.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.sopt.app.domain.enums.NotificationCategory.OFFICIAL_NOTICE;

import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.sopt.app.application.notification.OfficialNoticeMemberService.Member;
import org.sopt.app.application.platform.PlatformService;
import org.sopt.app.application.platform.dto.PlatformUserInfoResponse;
import org.sopt.app.application.platform.dto.PlatformUserInfoResponse.SoptActivities;
import org.sopt.app.common.exception.NotFoundException;
import org.sopt.app.common.response.ErrorCode;
import org.sopt.app.interfaces.postgres.OfficialNoticeMemberRepository;
import org.sopt.app.interfaces.postgres.OfficialNoticeMemberRepository.NoticeRecipientStatus;

@ExtendWith(MockitoExtension.class)
class OfficialNoticeMemberServiceTest {

    private static final LocalDateTime TRUSTED_SINCE = LocalDateTime.of(2026, 12, 7, 12, 0);
    private static final long NOTICE_ID = 42L;
    private static final String AUTHORIZATION = "Bearer test-token";

    @Mock
    private OfficialNoticeMemberRepository officialNoticeMemberRepository;

    @Mock
    private OperationOfficialNoticeClient operationOfficialNoticeClient;

    @Mock
    private PlatformService platformService;

    private OfficialNoticeMemberService officialNoticeMemberService;

    @BeforeEach
    void setUp() {
        officialNoticeMemberService = new OfficialNoticeMemberService(
                officialNoticeMemberRepository, operationOfficialNoticeClient, platformService,
                TRUSTED_SINCE.toString());
    }

    @Test
    void deniesLookupWhenTrustedIngressIsNotConfigured() {
        var disabledService = new OfficialNoticeMemberService(
                officialNoticeMemberRepository, operationOfficialNoticeClient, platformService, "");

        assertThatThrownBy(() -> disabledService.getMembers(1L, NOTICE_ID, AUTHORIZATION))
                .isInstanceOf(NotFoundException.class);
        verifyNoInteractions(officialNoticeMemberRepository, operationOfficialNoticeClient, platformService);
    }

    @Test
    void ordersMembersWithinTheirTabAndKeepsRecipientsWithoutProfile() {
        when(officialNoticeMemberRepository.findNoticeRecipientStatuses(NOTICE_ID, OFFICIAL_NOTICE, 1L, TRUSTED_SINCE))
                .thenReturn(List.of(status(2, 0), status(3, 0), status(1, 0), status(4, 2), status(5, 1),
                        status(6, 0), status(7, 0)));
        when(platformService.getPlatformUserInfosResponseSmart(List.of(2L, 3L, 1L, 4L, 5L, 6L, 7L)))
                .thenReturn(List.of(profile(1, "Zoe"), profile(2, "Amy"), profile(3, "김솝트"),
                        profile(4, "박솝트"), profile(6, "강솝트"), profile(7, "Bob")));

        var members = officialNoticeMemberService.getMembers(1L, NOTICE_ID, AUTHORIZATION);

        assertThat(members.readMembers()).extracting(Member::userId).containsExactly(4L, 5L);
        assertThat(members.unreadMembers()).extracting(Member::userId).containsExactly(1L, 6L, 3L, 2L, 7L);
        assertThat(members.readMembers().getFirst().part()).isEqualTo("서버");
        assertThat(members.readMembers().getLast().name()).isNull();
    }

    @Test
    void rejectsUsersWithNoReceiptBeforeLookingUpProfiles() {
        when(officialNoticeMemberRepository.findNoticeRecipientStatuses(NOTICE_ID, OFFICIAL_NOTICE, 1L, TRUSTED_SINCE))
                .thenReturn(List.of());

        assertThatThrownBy(() -> officialNoticeMemberService.getMembers(1L, NOTICE_ID, AUTHORIZATION))
                .isInstanceOf(NotFoundException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.NOTIFICATION_NOT_FOUND);
        verifyNoInteractions(operationOfficialNoticeClient, platformService);
    }

    @Test
    void rejectsDeletedNoticesEvenWhenReceiptsRemain() {
        when(officialNoticeMemberRepository.findNoticeRecipientStatuses(NOTICE_ID, OFFICIAL_NOTICE, 1L, TRUSTED_SINCE))
                .thenReturn(List.of(status(1, 1)));
        doThrow(new NotFoundException(ErrorCode.NOTIFICATION_NOT_FOUND))
                .when(operationOfficialNoticeClient).requireAccessibleNotice(NOTICE_ID, AUTHORIZATION);

        assertThatThrownBy(() -> officialNoticeMemberService.getMembers(1L, NOTICE_ID, AUTHORIZATION))
                .isInstanceOf(NotFoundException.class);
        verifyNoInteractions(platformService);
    }

    private NoticeRecipientStatus status(long userId, long readCount) {
        return new NoticeRecipientStatus() {
            @Override
            public Long getUserId() {
                return userId;
            }

            @Override
            public long getReadCount() {
                return readCount;
            }
        };
    }

    private PlatformUserInfoResponse profile(int userId, String name) {
        return new PlatformUserInfoResponse(userId, name, "profile-image", null, null, null, 39,
                List.of(new SoptActivities(1, 39, "서버", null, true)));
    }
}
