package com.shanyangcode.infinitechatagent.config;

import dev.langchain4j.community.store.memory.chat.redis.RedisChatMemoryStore;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "spring.data.redis")
@Data
public class RedisChatMemoryStoreConfig {

    private String host;

    private int port;

    private String password;

    private String username = "default";

    private long ttl;

    @Bean
    public RedisChatMemoryStore redisChatMemoryStore() {
        var builder = RedisChatMemoryStore.builder()
                .host(host)
                .port(port)
                .ttl(ttl);
        if (password != null && !password.isBlank()) {
            builder.user(username).password(password);
        }
        return builder.build();
    }
}
