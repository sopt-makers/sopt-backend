package org.sopt.app.presentation.notification;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.sopt.app.application.notification.OfficialNoticeMemberService;
import org.sopt.app.application.notification.OfficialNoticeMemberService.Member;
import org.sopt.app.application.notification.OfficialNoticeMemberService.Members;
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
            @ApiResponse(responseCode = "200", description = "공식 공지 확인 현황",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = MembersSuccess.class))),
            @ApiResponse(responseCode = "400", description = "noticeId가 정수 형식이 아님",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = MembersFailure.class))),
            @ApiResponse(responseCode = "401", description = "앱 토큰 누락 또는 인증 실패",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = MembersFailure.class))),
            @ApiResponse(responseCode = "404", description = "대상이 아니거나 조회할 수 없는 공식 공지",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = MembersFailure.class))),
            @ApiResponse(responseCode = "500", description = "외부 서버 통신 또는 응답 오류",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = MembersFailure.class)))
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

    @Schema(name = "OfficialNoticeMembers")
    public record MembersResponse(
            @Schema(description = "읽은 멤버 수", example = "1") int readCount,
            @Schema(description = "안 읽은 멤버 수", example = "0") int unreadCount,
            @Schema(description = "읽은 멤버 목록. 없으면 빈 배열") List<MemberResponse> readMembers,
            @Schema(description = "안 읽은 멤버 목록. 없으면 빈 배열") List<MemberResponse> unreadMembers
    ) {
        private static MembersResponse from(Members members) {
            return new MembersResponse(members.readMembers().size(), members.unreadMembers().size(),
                    members.readMembers().stream().map(MemberResponse::from).toList(),
                    members.unreadMembers().stream().map(MemberResponse::from).toList());
        }
    }

    @Schema(name = "OfficialNoticeMember")
    public record MemberResponse(
            @Schema(description = "앱 유저 ID", example = "7") Long userId,
            @Schema(description = "이름", example = "김솝트", nullable = true) String name,
            @Schema(description = "프로필 이미지 URL", nullable = true) String profileImage,
            @Schema(description = "최근 활동 파트", example = "서버", nullable = true) String part
    ) {
        private static MemberResponse from(Member member) {
            return new MemberResponse(member.userId(), member.name(), member.profileImage(), member.part());
        }
    }

    // Swagger models the final JSON after UnifiedAppResponseFilter.
    @Schema(name = "OfficialNoticeMembersSuccess")
    record MembersSuccess(
            @Schema(example = "true") boolean success,
            @Schema(example = "OK") String message,
            MembersResponse data
    ) {
    }

    @Schema(name = "OfficialNoticeMembersFailure")
    record MembersFailure(
            @Schema(example = "false") boolean success,
            @Schema(description = "실패 사유") String message,
            @Schema(description = "오류 응답의 data는 null", nullable = true) Object data
    ) {
    }
}
