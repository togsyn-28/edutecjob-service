package com.togsyn.tech.config;

import com.togsyn.tech.service.GdEditorialPreviewService;
import com.togsyn.tech.service.UserQueryService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Arrays;
import java.util.Set;

@Configuration(proxyBeanMethods=false)
@Profile("gd-editorial-preview & !prod & !production")
@ConditionalOnProperty(name="academy.gd-editorial-preview.enabled", havingValue="true")
public class GdEditorialPreviewConfiguration {
    @Bean
    GdEditorialPreviewService gdEditorialPreviewService(Environment env, UserQueryService users) {
        if (Arrays.stream(env.getActiveProfiles()).anyMatch(p -> p.toLowerCase().contains("prod"))
            || !Set.of("127.0.0.1", "::1", "[::1]").contains(env.getProperty("server.address", "")))
            throw new IllegalStateException("GD preview requires explicit loopback binding and nonproduction profiles");
        Path root=Path.of(env.getRequiredProperty("academy.gd-editorial-preview.root"));
        if (!root.equals(Path.of("/Users/apple/Documents/frontend/edutecjob-ui")))
            throw new IllegalStateException("GD preview source root is not allowlisted");
        var limits=new GdEditorialPreviewService.Limits(
            env.getProperty("academy.gd-editorial-preview.max-sessions", Integer.class, 50),
            env.getProperty("academy.gd-editorial-preview.per-user-sessions", Integer.class, 5),
            env.getProperty("academy.gd-editorial-preview.retention-seconds", Integer.class, 14400));
        return GdEditorialPreviewService.load(root, users, Clock.systemUTC(), limits);
    }
}
