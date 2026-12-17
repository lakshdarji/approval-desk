package io.github.lakshdarji.approvals;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.io.IOException;
import java.net.ServerSocket;
import org.springframework.boot.data.redis.autoconfigure.DataRedisConnectionDetails;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import redis.embedded.RedisServer;

/** Real PostgreSQL and Redis servers on free ports, started from Maven dependencies. No Docker needed. */
@TestConfiguration(proxyBeanMethods = false)
public class LocalServers {

    @Bean(destroyMethod = "close")
    EmbeddedPostgres postgres() throws IOException { return EmbeddedPostgres.start(); }

    @Bean(initMethod = "start", destroyMethod = "stop")
    RedisServer redis() throws IOException {
        int port;
        try (var socket = new ServerSocket(0)) { port = socket.getLocalPort(); }
        return RedisServer.newRedisServer().port(port).setting("bind 127.0.0.1").setting("save \"\"").build();
    }

    /** Takes the place of the spring.datasource settings. */
    @Bean
    JdbcConnectionDetails database(EmbeddedPostgres postgres) {
        return new JdbcConnectionDetails() {
            public String getJdbcUrl() { return postgres.getJdbcUrl("postgres", "postgres"); }
            public String getUsername() { return "postgres"; }
            public String getPassword() { return "postgres"; }
        };
    }

    /** Takes the place of the spring.data.redis settings. */
    @Bean
    DataRedisConnectionDetails cache(RedisServer redis) {
        return new DataRedisConnectionDetails() {
            public Standalone getStandalone() { return Standalone.of("127.0.0.1", redis.ports().get(0)); }
        };
    }
}
