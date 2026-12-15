package org.sopt.app.application.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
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

    private static final long NOTICE_ID = 42L;
    private static final String AUTHORIZATION = "Bearer test-token";

    @Mock
    private OfficialNoticeMemberRepository officialNoticeMemberRepository;

    @Mock
    private OperationOfficialNoticeClient operationOfficialNoticeClient;

    @Mock
    private PlatformService platformService;

    @InjectMocks
    private OfficialNoticeMemberService officialNoticeMemberService;

    @Test
    void ordersMembersWithinTheirTabAndKeepsRecipientsWithoutProfile() {
        when(officialNoticeMemberRepository.findNoticeRecipientStatuses(NOTICE_ID, 1L))
                .thenReturn(List.of(status(2, false), status(3, false), status(1, false), status(4, true),
                        status(5, true), status(6, false), status(7, false)));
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
        when(officialNoticeMemberRepository.findNoticeRecipientStatuses(NOTICE_ID, 1L))
                .thenReturn(List.of());

        assertThatThrownBy(() -> officialNoticeMemberService.getMembers(1L, NOTICE_ID, AUTHORIZATION))
                .isInstanceOf(NotFoundException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.NOTIFICATION_NOT_FOUND);
        verifyNoInteractions(operationOfficialNoticeClient, platformService);
    }

    @Test
    void rejectsDeletedNoticesEvenWhenReceiptsRemain() {
        when(officialNoticeMemberRepository.findNoticeRecipientStatuses(NOTICE_ID, 1L))
                .thenReturn(List.of(status(1, true)));
        doThrow(new NotFoundException(ErrorCode.NOTIFICATION_NOT_FOUND))
                .when(operationOfficialNoticeClient).requireAccessibleNotice(NOTICE_ID, AUTHORIZATION);

        assertThatThrownBy(() -> officialNoticeMemberService.getMembers(1L, NOTICE_ID, AUTHORIZATION))
                .isInstanceOf(NotFoundException.class);
        verifyNoInteractions(platformService);
    }

    private NoticeRecipientStatus status(long userId, boolean read) {
        return new NoticeRecipientStatus(userId, read);
    }

    private PlatformUserInfoResponse profile(int userId, String name) {
        return new PlatformUserInfoResponse(userId, name, "profile-image", null, null, null, 39,
                List.of(new SoptActivities(1, 39, "서버", null, true)));
    }
}
