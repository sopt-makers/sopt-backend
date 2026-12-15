package org.sopt.app.application.notification;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.sopt.app.common.exception.ClientException;
import org.sopt.app.common.exception.NotFoundException;
import org.sopt.app.common.response.ErrorCode;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class OperationOfficialNoticeClientTest {

    private static final String NOTICE_URL = "https://operation.example/api/v1/app/notices/42";
    private static final String AUTHORIZATION = "Bearer test-token";

    private MockRestServiceServer server;
    private OperationOfficialNoticeClient client;

    @BeforeEach
    void setUp() {
        var builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new OperationOfficialNoticeClient(builder.build(), "https://operation.example/");
    }

    @Test
    void checksTheExistingDetailApiWithTheSameAppToken() {
        server.expect(requestTo(NOTICE_URL)).andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andRespond(withSuccess("""
                        {"success":true,"message":"OK","data":{"id":42,"title":"test"}}
                        """, MediaType.APPLICATION_JSON));

        client.requireAccessibleNotice(42L, AUTHORIZATION);

        server.verify();
    }

    @Test
    void mapsInaccessibleNoticesToNotFound() {
        server.expect(requestTo(NOTICE_URL)).andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> client.requireAccessibleNotice(42L, AUTHORIZATION))
                .isInstanceOf(NotFoundException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.NOTIFICATION_NOT_FOUND);
        server.verify();
    }

    @Test
    void failsClosedOnRedirectOrUnexpectedStatus() {
        server.expect(requestTo(NOTICE_URL)).andRespond(withStatus(HttpStatus.FOUND));
        server.expect(requestTo(NOTICE_URL)).andRespond(withStatus(HttpStatus.BAD_GATEWAY));

        for (int call = 0; call < 2; call++) {
            assertThatThrownBy(() -> client.requireAccessibleNotice(42L, AUTHORIZATION))
                    .isInstanceOf(ClientException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.RESPONSE_ERROR);
        }
        server.verify();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"success\":false,\"data\":{\"id\":42}}",
            "{\"success\":true,\"data\":{\"id\":43}}",
            "{\"success\":true,\"data\":null}",
            "not json"
    })
    void rejectsAnUnexpectedNoticeResponseEvenWithOkStatus(String response) {
        server.expect(requestTo(NOTICE_URL)).andRespond(withSuccess(response, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.requireAccessibleNotice(42L, AUTHORIZATION))
                .isInstanceOf(ClientException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.RESPONSE_ERROR);
        server.verify();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "not a URL", "http://operation.example"})
    void unavailableOperationUrlDoesNotPreventAppStartup(String operationUrl) {
        var unconfiguredClient = new OperationNoticeClientConfig().operationOfficialNoticeClient(operationUrl, 1000, 1000);

        assertThatThrownBy(() -> unconfiguredClient.requireAccessibleNotice(42L, AUTHORIZATION))
                .isInstanceOf(ClientException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.RESPONSE_ERROR);
    }
}
