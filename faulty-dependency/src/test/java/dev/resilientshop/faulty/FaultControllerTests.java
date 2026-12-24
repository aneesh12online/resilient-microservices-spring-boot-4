package dev.resilientshop.faulty;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class FaultControllerTests {

    @Autowired
    MockMvc mockMvc;

    @Test
    void injectsErrorsWhenToldTo() {
        RestTestClient client = RestTestClient.bindTo(mockMvc).build();
        client.put().uri("/fault").contentType(MediaType.APPLICATION_JSON)
                .body(new Fault(0, 1.0, 503)).exchange().expectStatus().isOk();
        client.get().uri("/api/anything").exchange().expectStatus().isEqualTo(503);
    }
}
