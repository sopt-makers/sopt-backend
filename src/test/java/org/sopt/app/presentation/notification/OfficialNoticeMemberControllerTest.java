package org.sopt.app.presentation.notification;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.sopt.app.application.notification.OfficialNoticeMemberService;
import org.sopt.app.application.notification.OfficialNoticeMemberService.Member;
import org.sopt.app.application.notification.OfficialNoticeMemberService.Members;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class OfficialNoticeMemberControllerTest {

    @Test
    void includesCountsForBothTabs() throws Exception {
        var service = mock(OfficialNoticeMemberService.class);
        var mockMvc = MockMvcBuilders.standaloneSetup(new OfficialNoticeMemberController(service))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
        when(service.getMembers(7L, 42L, "Bearer test-token")).thenReturn(new Members(
                List.of(new Member(7L, "김솝트", "profile-image", "서버")), List.of()));
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(7L, null, List.of()));
        try {
            mockMvc.perform(get("/api/v2/official-notices/42/members")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer test-token"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.readCount").value(1))
                    .andExpect(jsonPath("$.readMembers[0].userId").value(7))
                    .andExpect(jsonPath("$.readMembers[0].part").value("서버"))
                    .andExpect(jsonPath("$.unreadCount").value(0))
                    .andExpect(jsonPath("$.unreadMembers").isEmpty());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
