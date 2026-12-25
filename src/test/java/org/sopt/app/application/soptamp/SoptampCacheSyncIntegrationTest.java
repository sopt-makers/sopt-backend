package org.sopt.app.application.soptamp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sopt.app.application.rank.RankCacheService;
import org.sopt.app.application.soptamp.SoptampEvent.SoptampUserScoreCacheSyncEvent;
import org.sopt.app.common.event.EventPublisher;
import org.sopt.app.common.exception.BadRequestException;
import org.sopt.app.domain.entity.soptamp.SoptampUser;
import org.sopt.app.interfaces.postgres.AppjamUserRepository;
import org.sopt.app.interfaces.postgres.SoptampUserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;

@SpringJUnitConfig
@RecordApplicationEvents
@TestPropertySource(properties = {"sopt.current.generation=37", "makers.app.soptamp.appjam-mode=false"})
class SoptampCacheSyncIntegrationTest {

    @Configuration
    @EnableTransactionManagement
    @Import({SoptampUserService.class, SoptampEventListener.class, EventPublisher.class})
    static class Config {
        @Bean
        PlatformTransactionManager transactionManager(DataSource dataSource) {
            return new DataSourceTransactionManager(dataSource);
        }
    }

    @Autowired
    private SoptampUserService soptampUserService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @MockBean
    private DataSource dataSource;

    @MockBean
    private SoptampUserRepository soptampUserRepository;

    @MockBean
    private AppjamUserRepository appjamUserRepository;

    @MockBean
    private RankCacheService rankCacheService;

    @BeforeEach
    void setUp() throws SQLException {
        when(dataSource.getConnection()).thenReturn(mock(Connection.class));
        var user = SoptampUser.builder().userId(1L).generation(37L).totalPoints(10L).build();
        when(soptampUserRepository.findByUserId(1L)).thenReturn(Optional.of(user));
    }

    @Test
    void rollsBackWithoutUpdatingCacheWhenUserIsMissing() {
        assertThatThrownBy(() -> soptampUserService.addPointByLevel(-1L, 1))
                .isInstanceOf(BadRequestException.class);

        verifyNoInteractions(rankCacheService);
    }

    @Test
    void skipsCacheSyncWhenTransactionRollsBackAfterPublishing(@Autowired ApplicationEvents events) {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            soptampUserService.addPointByLevel(1L, 1);
            assertThat(events.stream(SoptampUserScoreCacheSyncEvent.class))
                    .extracting(SoptampUserScoreCacheSyncEvent::getUserId).containsExactly(1L);
            status.setRollbackOnly();
        });

        verifyNoInteractions(rankCacheService);
    }

    @Test
    void updatesCacheOnlyAfterCommit() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            soptampUserService.addPointByLevel(1L, 1);
            verifyNoInteractions(rankCacheService);
        });

        verify(rankCacheService).updateScore(1L, 11L);
    }
}
