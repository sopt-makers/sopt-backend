package org.sopt.app.presentation.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import org.sopt.app.application.notification.NotificationService;
import org.sopt.app.domain.entity.Notification;
import org.sopt.app.domain.enums.NotificationCategory;
import org.sopt.app.domain.enums.NotificationType;
import org.sopt.app.presentation.notification.NotificationRequest.RegisterNotificationRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class NotificationControllerTest {

    private static final Long USER_ID = 1001L;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private NotificationController notificationController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(notificationController)
                .setCustomArgumentResolvers(
                        new AuthenticationPrincipalArgumentResolver(),
                        new PageableHandlerMethodArgumentResolver()
                )
                .build();
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(USER_ID, null, List.of()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private Notification officialNotice() {
        return Notification.builder()
                .userId(USER_ID)
                .notificationId("notification-7001")
                .title("12월 총회 안내")
                .content("12월 총회 일정을 안내드립니다.")
                .type(NotificationType.SEND)
                .category(NotificationCategory.OFFICIAL_NOTICE)
                .noticeId(4242L)
                .isRead(false)
                .build();
    }

    @Nested
    @DisplayName("알림 목록")
    class NotificationList {

        @Nested
        @DisplayName("공식 공지를 카테고리로 걸러 조회한다")
        class FilterOfficialNotice {

            @Test
            @DisplayName("SUCCESS_카테고리가 OFFICIAL_NOTICE면 그 카테고리로 조회하고 공지 id를 내려준다")
            void filtersByOfficialNoticeCategory() throws Exception {
                // given
                when(notificationService.findNotificationListByCategory(
                        eq(USER_ID), any(Pageable.class), eq(NotificationCategory.OFFICIAL_NOTICE)))
                        .thenReturn(List.of(officialNotice()));

                // when & then
                mockMvc.perform(get("/api/v2/notification/all").param("category", "OFFICIAL_NOTICE"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.length()").value(1))
                        .andExpect(jsonPath("$[0].category").value("OFFICIAL_NOTICE"))
                        .andExpect(jsonPath("$[0].noticeId").value(4242));
                verify(notificationService).findNotificationListByCategory(
                        eq(USER_ID), any(Pageable.class), eq(NotificationCategory.OFFICIAL_NOTICE));
            }
        }
    }

    @Nested
    @DisplayName("알림 등록")
    class RegisterNotification {

        private RegisterNotificationRequest registeredRequest() {
            ArgumentCaptor<RegisterNotificationRequest> captor = ArgumentCaptor.forClass(RegisterNotificationRequest.class);
            verify(notificationService).registerNotification(captor.capture());
            return captor.getValue();
        }

        @Nested
        @DisplayName("공지 id 없이 보낸 기존 요청을 검증을 거쳐 200으로 받는다")
        class AcceptWithoutNoticeIdThroughValidation {

            @Test
            @DisplayName("SUCCESS_공지 id 필드가 없는 요청을 200으로 받고 공지 id null로 등록한다")
            void acceptsRequestWithoutNoticeIdField() throws Exception {
                // given
                String body = """
                        {"id":"notification-7001","userIds":["1001"],"title":"제목","content":"내용",
                         "type":"SEND","category":"NOTICE"}
                        """;

                // when
                mockMvc.perform(post("/api/v2/notification").contentType(MediaType.APPLICATION_JSON).content(body))
                        .andExpect(status().isOk());

                // then
                assertThat(registeredRequest().getNoticeId()).isNull();
            }

            @Test
            @DisplayName("SUCCESS_공지 id를 null로 보낸 요청을 200으로 받고 공지 id null로 등록한다")
            void acceptsRequestWithNullNoticeId() throws Exception {
                // given
                String body = """
                        {"id":"notification-7001","userIds":["1001"],"title":"제목","content":"내용",
                         "type":"SEND","category":"NOTICE","noticeId":null}
                        """;

                // when
                mockMvc.perform(post("/api/v2/notification").contentType(MediaType.APPLICATION_JSON).content(body))
                        .andExpect(status().isOk());

                // then
                assertThat(registeredRequest().getNoticeId()).isNull();
            }
        }

        @Nested
        @DisplayName("공식 공지의 공지 id를 받아 등록한다")
        class AcceptOfficialNotice {

            @Test
            @DisplayName("SUCCESS_숫자로 온 공지 id를 그대로 등록한다")
            void acceptsNumericNoticeId() throws Exception {
                // given
                String body = """
                        {"id":"notification-7001","userIds":["1001"],"title":"제목","content":"내용",
                         "type":"SEND","category":"OFFICIAL_NOTICE","noticeId":4242}
                        """;

                // when
                mockMvc.perform(post("/api/v2/notification").contentType(MediaType.APPLICATION_JSON).content(body))
                        .andExpect(status().isOk());

                // then
                RegisterNotificationRequest request = registeredRequest();
                assertThat(request.getCategory()).isEqualTo(NotificationCategory.OFFICIAL_NOTICE);
                assertThat(request.getNoticeId()).isEqualTo(4242L);
            }
        }
    }

    @Nested
    @DisplayName("알림 일괄 읽음 처리")
    class UpdateAllNotificationIsRead {

        @Test
        @DisplayName("SUCCESS_카테고리 없이 부르면 카테고리 null로 일괄 읽음 처리를 맡긴다")
        void passesNullWithoutCategory() throws Exception {
            // when
            mockMvc.perform(patch("/api/v2/notification/read"))
                    .andExpect(status().isOk());

            // then
            verify(notificationService).updateAllNotificationIsRead(USER_ID, null);
        }

        @Test
        @DisplayName("SUCCESS_빈 경로로 불러도 일괄 읽음 처리를 맡긴다")
        void routesEmptyPathToReadAll() throws Exception {
            // when
            mockMvc.perform(patch("/api/v2/notification"))
                    .andExpect(status().isOk());

            // then
            verify(notificationService).updateAllNotificationIsRead(USER_ID, null);
        }

        @Test
        @DisplayName("SUCCESS_카테고리를 쉼표로 이어 보내면 카테고리 목록으로 받는다")
        void bindsCommaSeparatedCategories() throws Exception {
            // when
            mockMvc.perform(patch("/api/v2/notification/read").param("category", "NOTICE,NEWS"))
                    .andExpect(status().isOk());

            // then
            verify(notificationService).updateAllNotificationIsRead(
                    USER_ID, List.of(NotificationCategory.NOTICE, NotificationCategory.NEWS));
        }

        @Test
        @DisplayName("SUCCESS_카테고리를 여러 번 보내면 카테고리 목록으로 받는다")
        void bindsRepeatedCategories() throws Exception {
            // when
            mockMvc.perform(patch("/api/v2/notification/read").param("category", "NOTICE", "NEWS"))
                    .andExpect(status().isOk());

            // then
            verify(notificationService).updateAllNotificationIsRead(
                    USER_ID, List.of(NotificationCategory.NOTICE, NotificationCategory.NEWS));
        }
    }

    @Nested
    @DisplayName("알림 단건 읽음 처리")
    class UpdateSingleNotificationIsRead {

        @Test
        @DisplayName("SUCCESS_category를 붙여도 보지 않고 단건 읽음 처리를 맡긴다")
        void ignoresCategory() throws Exception {
            // when
            mockMvc.perform(patch("/api/v2/notification/read/notification-7001").param("category", "ABC"))
                    .andExpect(status().isOk());

            // then
            verify(notificationService).updateSingleNotificationIsRead(USER_ID, "notification-7001");
        }
    }
}
