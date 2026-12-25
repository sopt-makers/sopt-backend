package org.sopt.app.presentation.notification;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.sopt.app.application.notification.dto.OfficialNoticeMemberInfo;
import org.sopt.app.application.notification.dto.OfficialNoticeMemberInfo.Member;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class OfficialNoticeMemberResponse {

    @Schema(name = "OfficialNoticeMembers")
    public record MembersResponse(
            @Schema(description = "읽은 멤버 수", example = "1") int readCount,
            @Schema(description = "안 읽은 멤버 수", example = "0") int unreadCount,
            @Schema(description = "읽은 멤버 목록. 없으면 빈 배열") List<MemberResponse> readMembers,
            @Schema(description = "안 읽은 멤버 목록. 없으면 빈 배열") List<MemberResponse> unreadMembers
    ) {
        public static MembersResponse from(OfficialNoticeMemberInfo members) {
            return new MembersResponse(members.readMembers().size(), members.unreadMembers().size(),
                    members.readMembers().stream().map(MemberResponse::from).toList(),
                    members.unreadMembers().stream().map(MemberResponse::from).toList());
        }
    }

    @Schema(name = "OfficialNoticeReadCount")
    public record ReadCountResponse(
            @Schema(description = "공지를 확인한 멤버 수. 알림 기록이나 확인한 멤버가 없으면 0", example = "4") long readCount
    ) {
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
}
