package org.sopt.app.application.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.sopt.app.domain.entity.Notification;
import org.sopt.app.domain.entity.User;
import org.sopt.app.domain.enums.NotificationCategory;
import org.sopt.app.domain.enums.NotificationType;
import org.sopt.app.interfaces.postgres.NotificationRepository;
import org.sopt.app.interfaces.postgres.UserRepository;
import org.sopt.app.presentation.notification.NotificationRequest.RegisterNotificationRequest;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    private static final Long NOTICE_ID = 4242L;
    private static final String WARN_MESSAGE = "공식 공지 알림에 noticeId가 없습니다";

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private NotificationService notificationService;

    private final Logger serviceLogger = (Logger) LoggerFactory.getLogger(NotificationService.class);
    private final ListAppender<ILoggingEvent> logs = new ListAppender<>();

    @BeforeEach
    void attachLogs() {
        logs.start();
        serviceLogger.addAppender(logs);
    }

    @AfterEach
    void detachLogs() {
        serviceLogger.detachAppender(logs);
    }

    private List<ILoggingEvent> warnLogs() {
        return logs.list.stream().filter(event -> event.getLevel() == Level.WARN).toList();
    }

    @SuppressWarnings("unchecked")
    private List<Notification> savedNotifications() {
        ArgumentCaptor<List<Notification>> captor = ArgumentCaptor.forClass(List.class);
        verify(notificationRepository).saveAll(captor.capture());
        return captor.getValue();
    }

    private RegisterNotificationRequest request(
            NotificationType type, List<String> userIds, NotificationCategory category, Long noticeId
    ) {
        return RegisterNotificationRequest.builder()
                .notificationId("notification-7001")
                .userIds(userIds)
                .title("12월 총회 안내")
                .content("12월 총회 일정을 안내드립니다.")
                .type(type)
                .category(category)
                .noticeId(noticeId)
                .build();
    }

    @Nested
    @DisplayName("알림 등록")
    class RegisterNotification {

        @Nested
        @DisplayName("공지 id를 받으면 수신자마다 알림 행에 저장한다")
        class SaveNoticeId {

            @Test
            @DisplayName("SUCCESS_지정 발송이면 지정한 유저의 알림 행마다 공지 id를 저장한다")
            void savesNoticeIdForEachTargetUser() {
                // given
                RegisterNotificationRequest request = request(
                        NotificationType.SEND, List.of("1001", "1002"), NotificationCategory.OFFICIAL_NOTICE, NOTICE_ID);

                // when
                notificationService.registerNotification(request);

                // then
                assertThat(savedNotifications())
                        .extracting(Notification::getUserId, Notification::getNoticeId)
                        .containsExactlyInAnyOrder(
                                tuple(1001L, NOTICE_ID),
                                tuple(1002L, NOTICE_ID));
            }

            @Test
            @DisplayName("SUCCESS_전체 발송이면 모든 유저의 알림 행에 같은 공지 id를 저장한다")
            void savesNoticeIdForAllUsers() {
                // given
                when(userRepository.findAll()).thenReturn(List.of(
                        User.builder().id(1001L).build(),
                        User.builder().id(1002L).build(),
                        User.builder().id(1003L).build()));
                RegisterNotificationRequest request = request(
                        NotificationType.SEND_ALL, null, NotificationCategory.OFFICIAL_NOTICE, NOTICE_ID);

                // when
                notificationService.registerNotification(request);

                // then
                assertThat(savedNotifications())
                        .extracting(Notification::getNoticeId)
                        .containsExactly(NOTICE_ID, NOTICE_ID, NOTICE_ID);
            }
        }

        @Nested
        @DisplayName("공지 id가 없어도 지금처럼 저장한다")
        class SaveWithoutNoticeId {

            @Test
            @DisplayName("SUCCESS_일반 알림은 공지 id 없이 저장하고 경고 로그를 남기지 않는다")
            void savesGeneralNotificationWithoutNoticeId() {
                // given
                RegisterNotificationRequest request = request(
                        NotificationType.SEND, List.of("1001"), NotificationCategory.NOTICE, null);

                // when
                notificationService.registerNotification(request);

                // then
                assertThat(savedNotifications())
                        .singleElement()
                        .satisfies(notification -> {
                            assertThat(notification.getCategory()).isEqualTo(NotificationCategory.NOTICE);
                            assertThat(notification.getNoticeId()).isNull();
                        });
                assertThat(warnLogs()).isEmpty();
            }
        }

        @Nested
        @DisplayName("공식 공지인데 공지 id가 없으면 저장하고 경고 로그를 남긴다")
        class WarnWhenOfficialNoticeHasNoNoticeId {

            @Test
            @DisplayName("SUCCESS_공식 공지에 공지 id가 없으면 저장하고 알림 id를 담은 경고 로그를 한 번 남긴다")
            void warnsOnceWhenOfficialNoticeHasNoNoticeId() {
                // given 수신자가 둘이어도 로그는 요청당 한 번인지 보려고 유저를 둘로 고른다
                RegisterNotificationRequest request = request(
                        NotificationType.SEND, List.of("1001", "1002"), NotificationCategory.OFFICIAL_NOTICE, null);

                // when
                notificationService.registerNotification(request);

                // then
                assertThat(savedNotifications())
                        .extracting(Notification::getCategory, Notification::getNoticeId)
                        .containsExactly(
                                tuple(NotificationCategory.OFFICIAL_NOTICE, null),
                                tuple(NotificationCategory.OFFICIAL_NOTICE, null));
                assertThat(warnLogs())
                        .singleElement()
                        .extracting(ILoggingEvent::getFormattedMessage)
                        .asString()
                        .contains(WARN_MESSAGE, "notificationId=notification-7001");
            }
        }
    }
}
