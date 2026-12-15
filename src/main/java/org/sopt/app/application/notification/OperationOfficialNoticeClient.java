package org.sopt.app.application.notification;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.net.URI;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.sopt.app.common.exception.ClientException;
import org.sopt.app.common.exception.NotFoundException;
import org.sopt.app.common.response.ErrorCode;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

@RequiredArgsConstructor
class OperationOfficialNoticeClient {

    private final RestClient client;
    private final String server;

    void requireAccessibleNotice(Long noticeId, String authorization) {
        try {
            var notice = client.get()
                    .uri(noticeUri(noticeId))
                    .header(HttpHeaders.AUTHORIZATION, authorization)
                    .retrieve()
                    .onStatus(status -> !status.isSameCodeAs(HttpStatus.OK), (request, response) -> {
                        if (response.getStatusCode().isSameCodeAs(HttpStatus.NOT_FOUND)) {
                            throw new NotFoundException(ErrorCode.NOTIFICATION_NOT_FOUND);
                        }
                        throw new ClientException(ErrorCode.RESPONSE_ERROR);
                    })
                    .body(NoticeResponse.class);
            if (notice == null || !notice.success() || notice.data() == null
                    || !Objects.equals(notice.data().id(), noticeId)) {
                throw new ClientException(ErrorCode.RESPONSE_ERROR);
            }
        } catch (ResourceAccessException e) {
            throw new ClientException(ErrorCode.COMMUNICATION_ERROR);
        } catch (RestClientException e) {
            throw new ClientException(ErrorCode.RESPONSE_ERROR);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record NoticeResponse(boolean success, NoticeData data) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record NoticeData(Long id) {
    }

    private URI noticeUri(Long noticeId) {
        try {
            URI uri = URI.create(server);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getRawUserInfo() != null) {
                throw new ClientException(ErrorCode.RESPONSE_ERROR);
            }
            return UriComponentsBuilder.fromUri(uri).pathSegment("api", "v1", "app", "notices", "{noticeId}")
                    .buildAndExpand(noticeId).toUri();
        } catch (IllegalArgumentException e) {
            throw new ClientException(ErrorCode.RESPONSE_ERROR);
        }
    }
}
