package com.bankpilot.booking;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Shared helper for the booking integration tests: signs up a customer and returns key and profile id. */
final class BookingTestSupport {

    record Customer(String apiKey, String profileId) {
    }

    private BookingTestSupport() {
    }

    static Customer signUpCustomer(MockMvc mockMvc, ObjectMapper objectMapper) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("userType", "CUSTOMER");
        body.put("name", "Booking Customer");
        body.put("email", "booking-" + UUID.randomUUID() + "@example.com");
        body.put("phone", "+910000000003");
        body.put("username", "booking-" + UUID.randomUUID());
        body.put("password", "Integ@Pass-9876");
        String json = mockMvc.perform(post("/auth/signup").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        JsonNode node = objectMapper.readTree(json);
        return new Customer(node.get("apiKey").asText(), node.get("profileId").asText());
    }
}
