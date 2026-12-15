package org.sopt.app.application.notification.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OperationNoticeResponse(boolean success, NoticeData data) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record NoticeData(Long id) {
    }
}
