package org.sopt.app.application.notification.dto;

import java.util.List;
import org.sopt.app.application.platform.dto.PlatformUserInfoResponse;

public record OfficialNoticeMemberInfo(List<Member> readMembers, List<Member> unreadMembers) {

    public record Member(Long userId, String name, String profileImage, String part) {

        public static Member of(Long userId, PlatformUserInfoResponse profile) {
            if (profile == null) {
                return new Member(userId, null, null, null);
            }
            var latestActivity = profile.getLatestSoptActivity();
            return new Member(userId, profile.name(), profile.profileImage(),
                    latestActivity == null ? null : latestActivity.part());
        }
    }
}
