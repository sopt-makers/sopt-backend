package org.sopt.app.presentation.notification;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.sopt.app.application.notification.OfficialNoticeMemberService;
import org.sopt.app.application.notification.dto.OfficialNoticeMemberInfo;
import org.sopt.app.application.notification.dto.OfficialNoticeMemberInfo.Member;
import org.sopt.app.common.exception.NotFoundException;
import org.sopt.app.common.response.CommonControllerAdvice;
import org.sopt.app.common.response.ErrorCode;
import org.sopt.app.common.response.UnifiedAppResponseFilter;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class OfficialNoticeMemberControllerTest {

    @ParameterizedTest
    @ValueSource(longs = {0L, 4L})
    void returnsOnlyReadCountInTheCommonResponse(long readCount) throws Exception {
        var service = mock(OfficialNoticeMemberService.class);
        var mockMvc = MockMvcBuilders.standaloneSetup(new OfficialNoticeMemberController(service))
                .addFilters(new UnifiedAppResponseFilter(new ObjectMapper()))
                .build();
        when(service.getReadCount(42L)).thenReturn(readCount);

        mockMvc.perform(get("/api/v2/official-notices/42/read-count")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer test-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("OK"))
                .andExpect(jsonPath("$.data.readCount").value(readCount))
                .andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    void includesCountsForBothTabs() throws Exception {
        var service = mock(OfficialNoticeMemberService.class);
        var mockMvc = MockMvcBuilders.standaloneSetup(new OfficialNoticeMemberController(service))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .addFilters(new UnifiedAppResponseFilter(new ObjectMapper()))
                .build();
        when(service.getMembers(7L, 42L)).thenReturn(new OfficialNoticeMemberInfo(
                List.of(new Member(7L, "김솝트", null, "서버")), List.of()));
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(7L, null, List.of()));
        try {
            mockMvc.perform(get("/api/v2/official-notices/42/members")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer test-token"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.message").value("OK"))
                    .andExpect(jsonPath("$.data.readCount").value(1))
                    .andExpect(jsonPath("$.data.readMembers[0].userId").value(7))
                    .andExpect(jsonPath("$.data.readMembers[0].profileImage").value(nullValue()))
                    .andExpect(jsonPath("$.data.readMembers[0].part").value("서버"))
                    .andExpect(jsonPath("$.data.unreadCount").value(0))
                    .andExpect(jsonPath("$.data.unreadMembers").isEmpty());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void wrapsUnavailableNoticeAsNotFoundWithNullData() throws Exception {
        var service = mock(OfficialNoticeMemberService.class);
        var mockMvc = MockMvcBuilders.standaloneSetup(new OfficialNoticeMemberController(service))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new CommonControllerAdvice())
                .addFilters(new UnifiedAppResponseFilter(new ObjectMapper()))
                .build();
        when(service.getMembers(7L, 42L))
                .thenThrow(new NotFoundException(ErrorCode.NOTIFICATION_NOT_FOUND));
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(7L, null, List.of()));
        try {
            mockMvc.perform(get("/api/v2/official-notices/42/members")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer test-token"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.message").value("존재하지 않는 알림입니다."))
                    .andExpect(jsonPath("$.data").value(nullValue()));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
