package com.bankpilot.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** GET /branches and GET /officers through the real application context with the seeded demo data. */
@SpringBootTest
@AutoConfigureMockMvc
class BranchOfficerApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;

    private String apiKey;

    @BeforeEach
    void signUp() throws Exception {
        apiKey = BookingTestSupport.signUpCustomer(mockMvc, objectMapper).apiKey();
    }

    private ResultActions getWithKey(String path, String... params) throws Exception {
        var builder = get(path).header("x-api-key", apiKey);
        for (int i = 0; i < params.length; i += 2) {
            builder.param(params[i], params[i + 1]);
        }
        return mockMvc.perform(builder);
    }

    @Test
    void branchesByPinCodeAreSortedByDistanceWithNearestFirst() throws Exception {
        getWithKey("/branches", "pinCode", "560001")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].branchId").value("BR-001"))
                .andExpect(jsonPath("$[0].name").value("BankPilot MG Road Branch"))
                .andExpect(jsonPath("$[0].locationType").value("BRANCH"))
                .andExpect(jsonPath("$[0].distanceKm").value(0.0))
                .andExpect(jsonPath("$[0].services", hasItem("Home Loans")))
                .andExpect(jsonPath("$[*].branchId", not(hasItem("BR-005"))));

        JsonNode body = objectMapper.readTree(getWithKey("/branches", "pinCode", "560001", "radiusKm", "50")
                .andReturn().getResponse().getContentAsString());
        double previous = -1;
        for (JsonNode branch : body) {
            assertThat(branch.get("distanceKm").asDouble()).isGreaterThanOrEqualTo(previous);
            previous = branch.get("distanceKm").asDouble();
        }
    }

    @Test
    void branchesByCoordinatesFilterByLocationTypeAndRadius() throws Exception {
        getWithKey("/branches", "latitude", "12.9756", "longitude", "77.6050", "locationType", "ATM")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].branchId").value("BR-003"));
        getWithKey("/branches", "latitude", "12.9756", "longitude", "77.6050", "radiusKm", "0.5")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].branchId").value("BR-001"));
    }

    @Test
    void unknownPinCodeReturnsEmptyList() throws Exception {
        getWithKey("/branches", "pinCode", "999999")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void branchesWithoutPinCodeOrCoordinatesReturn400() throws Exception {
        getWithKey("/branches")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("Provide pinCode or latitude and longitude"));
    }

    @Test
    void invalidBranchQueryReturns400() throws Exception {
        getWithKey("/branches", "latitude", "12.9")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("latitude and longitude must both be provided"));
        getWithKey("/branches", "latitude", "95", "longitude", "77")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("latitude must be between -90 and 90"));
        getWithKey("/branches", "pinCode", "560001", "radiusKm", "0")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("radiusKm must be greater than 0"));
        getWithKey("/branches", "pinCode", "560001", "locationType", "MOON")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("locationType is invalid"));
    }

    @Test
    void branchesWithoutKeyReturn401() throws Exception {
        mockMvc.perform(get("/branches").param("pinCode", "560001"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void officersListSeededDataWithAvailableSlots() throws Exception {
        getWithKey("/officers")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].officerId").value("OFF-101"))
                .andExpect(jsonPath("$[0].name").value("Rahul Mehta"))
                .andExpect(jsonPath("$[0].role").value("LOAN_OFFICER"))
                .andExpect(jsonPath("$[0].specializations[0]").value("HOME"))
                .andExpect(jsonPath("$[0].branchId").value("BR-001"))
                .andExpect(jsonPath("$[0].branchName").value("BankPilot MG Road Branch"))
                .andExpect(jsonPath("$[0].email").value("rahul.mehta@bankpilot.example.com"))
                .andExpect(jsonPath("$[0].phone").value("+918012345678"))
                .andExpect(jsonPath("$[0].availableSlots").isNotEmpty());
    }

    @Test
    void officersFilterByProductCategoryAndBranch() throws Exception {
        JsonNode business = objectMapper.readTree(getWithKey("/officers", "productCategory", "BUSINESS")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(business).isNotEmpty();
        business.forEach(officer -> assertThat(officer.get("specializations").toString()).contains("BUSINESS"));

        getWithKey("/officers", "branchId", "BR-001", "productCategory", "EDUCATION")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].officerId").value("OFF-102"));
        getWithKey("/officers", "branchId", "NOPE")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void officersWithInvalidCategoryReturn400() throws Exception {
        getWithKey("/officers", "productCategory", "GOLD")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("productCategory is invalid"));
    }

    @Test
    void officersWithoutKeyReturn401() throws Exception {
        mockMvc.perform(get("/officers")).andExpect(status().isUnauthorized());
    }
}
