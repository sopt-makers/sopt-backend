package org.sopt.app.application.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.sopt.app.domain.enums.NotificationCategory.OFFICIAL_NOTICE;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.sopt.app.application.notification.dto.OfficialNoticeMemberInfo.Member;
import org.sopt.app.application.platform.PlatformService;
import org.sopt.app.application.platform.dto.PlatformUserInfoResponse;
import org.sopt.app.application.platform.dto.PlatformUserInfoResponse.SoptActivities;
import org.sopt.app.common.exception.NotFoundException;
import org.sopt.app.common.response.ErrorCode;
import org.sopt.app.interfaces.postgres.NotificationRepository;
import org.sopt.app.interfaces.postgres.NotificationRepository.NoticeRecipientStatus;

@ExtendWith(MockitoExtension.class)
class OfficialNoticeMemberServiceTest {

    private static final long NOTICE_ID = 42L;

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private PlatformService platformService;

    private OfficialNoticeMemberService officialNoticeMemberService;

    @BeforeEach
    void setUp() {
        officialNoticeMemberService = new OfficialNoticeMemberService(
                notificationRepository, platformService);
    }

    @Test
    void ordersMembersWithinTheirTabAndKeepsRecipientsWithoutProfile() {
        when(notificationRepository.findNoticeRecipientStatuses(NOTICE_ID, OFFICIAL_NOTICE))
                .thenReturn(List.of(new Recipient(2L, 0), new Recipient(3L, 0), new Recipient(1L, 0), new Recipient(4L, 2),
                        new Recipient(5L, 1), new Recipient(6L, 0), new Recipient(7L, 0)));
        when(platformService.getPlatformUserInfosResponseSmart(List.of(2L, 3L, 1L, 4L, 5L, 6L, 7L)))
                .thenReturn(List.of(profile(1, "Zoe"), profile(2, "Amy"), profile(3, "김솝트"),
                        profile(4, "박솝트"), profile(6, "강솝트"), profile(7, "Bob")));

        var members = officialNoticeMemberService.getMembers(1L, NOTICE_ID);

        assertThat(members.readMembers()).extracting(Member::userId).containsExactly(4L, 5L);
        assertThat(members.unreadMembers()).extracting(Member::userId).containsExactly(1L, 6L, 3L, 2L, 7L);
        assertThat(members.readMembers().getFirst().part()).isEqualTo("서버");
        assertThat(members.readMembers().getLast().name()).isNull();
    }

    @Test
    void rejectsNoticesWithNoNotificationRecordsBeforeLookingUpProfiles() {
        when(notificationRepository.findNoticeRecipientStatuses(NOTICE_ID, OFFICIAL_NOTICE))
                .thenReturn(List.of());

        assertThatThrownBy(() -> officialNoticeMemberService.getMembers(1L, NOTICE_ID))
                .isInstanceOf(NotFoundException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.NOTIFICATION_NOT_FOUND);
        verifyNoInteractions(platformService);
    }

    @Test
    void returnsMembersEvenWhenRequesterHasNoNotificationRecord() {
        when(notificationRepository.findNoticeRecipientStatuses(NOTICE_ID, OFFICIAL_NOTICE))
                .thenReturn(List.of(new Recipient(1L, 2), new Recipient(2L, 0)));
        when(platformService.getPlatformUserInfosResponseSmart(List.of(1L, 2L)))
                .thenReturn(List.of(profile(1, "김솝트"), profile(2, "박솝트")));

        var members = officialNoticeMemberService.getMembers(99L, NOTICE_ID);

        assertThat(members.readMembers()).extracting(Member::userId).containsExactly(1L);
        assertThat(members.unreadMembers()).extracting(Member::userId).containsExactly(2L);
    }

    @ParameterizedTest
    @ValueSource(longs = {0L, 4L})
    void countsReadMembersWithoutLoadingMembersOrProfiles(long readCount) {
        when(notificationRepository.countReadNoticeMembers(NOTICE_ID, OFFICIAL_NOTICE)).thenReturn(readCount);

        assertThat(officialNoticeMemberService.getReadCount(NOTICE_ID)).isEqualTo(readCount);

        verify(notificationRepository).countReadNoticeMembers(NOTICE_ID, OFFICIAL_NOTICE);
        verifyNoMoreInteractions(notificationRepository);
        verifyNoInteractions(platformService);
    }

    private record Recipient(Long userId, long readCount) implements NoticeRecipientStatus {
        @Override
        public Long getUserId() {
            return userId;
        }

        @Override
        public long getReadCount() {
            return readCount;
        }
    }

    private PlatformUserInfoResponse profile(int userId, String name) {
        return new PlatformUserInfoResponse(userId, name, "profile-image", null, null, null, 39,
                List.of(new SoptActivities(1, 39, "서버", null, true)));
    }
}
