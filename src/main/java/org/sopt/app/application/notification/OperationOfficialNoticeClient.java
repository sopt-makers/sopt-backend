package org.sopt.app.application.notification;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Objects;
import org.sopt.app.common.exception.ClientException;
import org.sopt.app.common.exception.NotFoundException;
import org.sopt.app.common.response.ErrorCode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
class OperationOfficialNoticeClient {

    private final @Nullable RestClient client;

    @Autowired
    OperationOfficialNoticeClient(
            @Value("${makers.operation.server:}") String server,
            @Value("${external.api.timeout.connect}") int connectTimeout,
            @Value("${external.api.timeout.read}") int readTimeout
    ) {
        this(buildClient(server, connectTimeout, readTimeout));
    }

    OperationOfficialNoticeClient(@Nullable RestClient client) {
        this.client = client;
    }

    void requireAccessibleNotice(Long noticeId, String authorization) {
        if (client == null) {
            throw new ClientException(ErrorCode.RESPONSE_ERROR);
        }
        try {
            var notice = client.get()
                    .uri("/api/v1/app/notices/{noticeId}", noticeId)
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

    @Nullable
    private static RestClient buildClient(String server, int connectTimeout, int readTimeout) {
        if (server.isBlank()) {
            return null;
        }
        URI uri;
        try {
            uri = URI.create(server);
        } catch (IllegalArgumentException e) {
            return null;
        }
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getRawUserInfo() != null) {
            return null;
        }
        var httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(connectTimeout))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        var factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofMillis(readTimeout));
        return RestClient.builder().baseUrl(server).requestFactory(factory).build();
    }
}
