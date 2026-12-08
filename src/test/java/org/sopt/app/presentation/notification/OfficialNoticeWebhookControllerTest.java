package org.sopt.app.presentation.notification;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sopt.app.application.notification.NotificationService;
import org.sopt.app.application.notification.OfficialNoticeWebhookPolicy;
import org.sopt.app.common.response.GlobalExceptionHandler;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class OfficialNoticeWebhookControllerTest {

    private static final String NOTICE = """
            {"id":"notice-id","category":"OFFICIAL_NOTICE","type":"SEND","title":"test",
             "noticeId":42,"userIds":["1"]}
            """;

    private NotificationService notificationService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        notificationService = mock(NotificationService.class);
        var policy = new OfficialNoticeWebhookPolicy("test-key", "2026-12-07T12:00:00");
        mockMvc = MockMvcBuilders.standaloneSetup(new NotificationController(notificationService, policy))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void rejectsUnsignedOfficialNoticeBeforeRegistration() throws Exception {
        mockMvc.perform(post("/api/v2/notification").contentType(MediaType.APPLICATION_JSON).content(NOTICE))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(notificationService);
    }

    @Test
    void acceptsOfficialNoticeWithTheConfiguredKey() throws Exception {
        mockMvc.perform(post("/api/v2/notification").contentType(MediaType.APPLICATION_JSON).content(NOTICE)
                        .header(OfficialNoticeWebhookPolicy.API_KEY_HEADER, "test-key"))
                .andExpect(status().isOk());

        verify(notificationService).registerNotification(any());
    }
}
