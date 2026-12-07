package com.example.erp;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Boots the whole application once (against the in-memory test database), so wiring problems
 * such as circular bean dependencies or invalid JPQL queries fail the build instead of production.
 */
@SpringBootTest
class ErpCopilotApplicationTests {

    @Test
    void contextLoads() {
    }
}
