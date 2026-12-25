package com.ganeum;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

class HealthCheckTest extends IntegrationTestSupport {

    @Test
    void healthIsUp() throws Exception {
        // when
        ResultActions response = mockMvc.perform(get("/actuator/health"));

        // then
        response.andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
    }
}
