package org.sopt.app.presentation.notification;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import lombok.RequiredArgsConstructor;
import org.sopt.app.application.notification.OfficialNoticeMemberService;
import org.sopt.app.presentation.notification.OfficialNoticeMemberResponse.MembersResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v2/official-notices")
@SecurityRequirement(name = "Authorization")
public class OfficialNoticeMemberController {

    private final OfficialNoticeMemberService officialNoticeMemberService;

    @Operation(
            summary = "공식 공지의 읽음 및 안 읽음 멤버 조회",
            description = "해당 공지의 수신자만 조회할 수 있습니다. 리마인드가 여러 건이어도 사용자당 한 번 집계합니다. "
                    + "각 목록은 본인, 한글 이름, 그 외 이름 순으로 정렬합니다."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "공식 공지 확인 현황"),
            @ApiResponse(responseCode = "400", description = "noticeId가 정수 형식이 아님", content = @Content),
            @ApiResponse(responseCode = "401", description = "앱 토큰 누락 또는 인증 실패", content = @Content),
            @ApiResponse(responseCode = "404", description = "대상이 아니거나 조회할 수 없는 공식 공지", content = @Content),
            @ApiResponse(responseCode = "500", description = "외부 서버 통신 또는 응답 오류", content = @Content)
    })
    @GetMapping("/{noticeId}/members")
    public ResponseEntity<MembersResponse> getMembers(
            @AuthenticationPrincipal Long userId,
            @Parameter(description = "알림 목록의 공식 공지 ID (notificationId와 다른 값)", example = "42")
            @PathVariable("noticeId") Long noticeId,
            @Parameter(hidden = true) @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization
    ) {
        return ResponseEntity.ok(MembersResponse.from(officialNoticeMemberService.getMembers(userId, noticeId, authorization)));
    }
}
