package org.sopt.app.application.notification;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
class OperationNoticeClientConfig {

    @Bean
    OperationOfficialNoticeClient operationOfficialNoticeClient(
            @Value("${makers.operation.server:}") String server,
            @Value("${external.api.timeout.connect}") int connectTimeout,
            @Value("${external.api.timeout.read}") int readTimeout
    ) {
        var httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(connectTimeout))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        var factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofMillis(readTimeout));
        return new OperationOfficialNoticeClient(RestClient.builder().requestFactory(factory).build(), server);
    }
}
