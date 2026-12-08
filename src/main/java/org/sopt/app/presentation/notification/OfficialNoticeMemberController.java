package org.sopt.app.presentation.notification;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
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

    @Operation(summary = "공식 공지의 읽음 및 안 읽음 멤버 조회")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "success"),
        @ApiResponse(responseCode = "401", description = "unauthorized", content = @Content),
        @ApiResponse(responseCode = "404", description = "조회할 수 없는 공식 공지", content = @Content),
        @ApiResponse(responseCode = "500", description = "server error", content = @Content)
    })
    @GetMapping("/{noticeId}/members")
    public ResponseEntity<MembersResponse> getMembers(
            @AuthenticationPrincipal Long userId, @PathVariable("noticeId") Long noticeId,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization
    ) {
        return ResponseEntity.ok(MembersResponse.from(officialNoticeMemberService.getMembers(userId, noticeId, authorization)));
    }

    public record MembersResponse(int readCount, int unreadCount, List<Member> readMembers, List<Member> unreadMembers) {
        private static MembersResponse from(Members members) {
            return new MembersResponse(members.readMembers().size(), members.unreadMembers().size(),
                    members.readMembers(), members.unreadMembers());
        }
    }
}
