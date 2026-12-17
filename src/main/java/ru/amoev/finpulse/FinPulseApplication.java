package ru.amoev.finpulse;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableScheduling;
import ru.amoev.finpulse.config.SystemTrust;

@SpringBootApplication
@EnableCaching
@EnableScheduling
@ConfigurationPropertiesScan
public class FinPulseApplication {

    public static void main(String[] args) {
        // Графики рисуются через AWT без экрана
        System.setProperty("java.awt.headless", "true");
        SystemTrust.install();
        SpringApplication.run(FinPulseApplication.class, args);
    }
}
