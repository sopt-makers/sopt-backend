package org.sopt.app.presentation.notification;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.*;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.util.List;
import jakarta.validation.Valid;
import java.util.Objects;
import lombok.*;
import org.sopt.app.application.notification.NotificationService;
import org.sopt.app.domain.entity.User;
import org.sopt.app.domain.enums.NotificationCategory;
import org.sopt.app.presentation.notification.NotificationResponse.NotificationSimple;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@AllArgsConstructor
@RequestMapping("/api/v2/notification")
@SecurityRequirement(name = "Authorization")
public class NotificationController {

    private final NotificationService notificationService;

    @Operation(summary = "알림 목록 조회")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "success"),
            @ApiResponse(responseCode = "500", description = "server error", content = @Content)
    })
    @GetMapping(value = "/all")
    public ResponseEntity<List<NotificationResponse.NotificationSimple>> findNotificationList(
            @AuthenticationPrincipal Long userId,
            @RequestParam(name = "category", required = false) NotificationCategory category,
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        if(Objects.isNull(category)) {
            val result = notificationService.findNotificationList(userId, pageable);
            return ResponseEntity.ok(result.stream().map(NotificationSimple::of).toList());
        } else {
            val result = notificationService.findNotificationListByCategory(userId, pageable, category);
            return ResponseEntity.ok(result.stream().map(NotificationSimple::of).toList());
        }
    }
    @Operation(summary = "알림 상세 조회")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "success"),
            @ApiResponse(responseCode = "500", description = "server error", content = @Content)
    })
    @GetMapping(value = "/detail/{notificationId}")
    public ResponseEntity<NotificationResponse.NotificationDetail> findNotificationDetail(
            @AuthenticationPrincipal Long userId,
            @PathVariable("notificationId") String notificationId
    ) {
        val result = notificationService.findNotification(userId, notificationId);
        return ResponseEntity.ok(
                NotificationResponse.NotificationDetail.of(result)
        );
    }

    @Operation(summary = "[External] 알림 서버로부터 알림 등록")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "success"),
            @ApiResponse(responseCode = "500", description = "server error", content = @Content)
    })
    @PostMapping
    public ResponseEntity<Object> registerNotification(
            @Valid @RequestBody NotificationRequest.RegisterNotificationRequest registerNotificationRequest
    ) {
        notificationService.registerNotification(registerNotificationRequest);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "알림 단건 읽음 처리")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "success"),
            @ApiResponse(responseCode = "500", description = "server error", content = @Content)
    })
    @PatchMapping(value = {"/read/{notificationId}", "/{notificationId}"})
    public ResponseEntity<Object> updateNotificationIsRead(
            @AuthenticationPrincipal Long userId,
            @PathVariable(name = "notificationId") String notificationId
    ) {
        notificationService.updateSingleNotificationIsRead(userId, notificationId);
        return ResponseEntity.ok().build();
    }

    @Operation(
            summary = "알림 일괄 읽음 처리",
            description = "category를 주면 그 카테고리만, 주지 않으면 공식 공지(OFFICIAL_NOTICE)를 뺀 전부를 읽음 처리합니다. "
                    + "공식 공지는 일괄 읽음 처리할 수 없습니다."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "success. data는 항상 null"),
            @ApiResponse(responseCode = "400", description = "category에 OFFICIAL_NOTICE나 없는 값이 있음", content = @Content),
            @ApiResponse(responseCode = "500", description = "server error", content = @Content)
    })
    @PatchMapping(value = {"/read", ""})
    public ResponseEntity<Object> updateAllNotificationIsRead(
            @AuthenticationPrincipal Long userId,
            @Parameter(
                    description = "읽음 처리할 카테고리. 선택 값이라 생략할 수 있습니다. "
                            + "생략하거나 category=처럼 비워 보내면 OFFICIAL_NOTICE를 뺀 전부를 읽음 처리합니다. "
                            + "여러 개는 category=NOTICE&category=NEWS 또는 category=NOTICE,NEWS로 보냅니다. "
                            + "OFFICIAL_NOTICE가 하나라도 있으면 400을 응답하고 아무것도 바꾸지 않습니다.",
                    required = false,
                    array = @ArraySchema(schema = @Schema(type = "string", allowableValues = {"NOTICE", "NEWS"}))
            )
            @RequestParam(name = "category", required = false) List<NotificationCategory> categories
    ) {
        notificationService.updateAllNotificationIsRead(userId, categories);
        return ResponseEntity.ok().build();
    }
}
