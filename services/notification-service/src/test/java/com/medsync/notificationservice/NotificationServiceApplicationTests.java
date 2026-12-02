package com.medsync.notificationservice;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "spring.config.location=classpath:/notification-service-test.yaml"
)
class NotificationServiceApplicationTests {

    @Test
    void contextLoads() {
    }

}
