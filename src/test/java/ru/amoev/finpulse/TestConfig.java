package ru.amoev.finpulse;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration
public class TestConfig {

    @Bean
    @Primary
    FakeHttpFetcher fakeHttpFetcher() {
        return new FakeHttpFetcher();
    }
}
