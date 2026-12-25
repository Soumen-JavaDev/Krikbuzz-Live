package com.krikbuzz.live;

import com.krikbuzz.live.config.AppProperties;
import com.krikbuzz.live.ai.GeminiProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableConfigurationProperties({AppProperties.class, GeminiProperties.class})
@EnableScheduling
@EnableAsync
public class KrikbuzzLiveApplication {

    public static void main(String[] args) {
        SpringApplication.run(KrikbuzzLiveApplication.class, args);
    }
}
