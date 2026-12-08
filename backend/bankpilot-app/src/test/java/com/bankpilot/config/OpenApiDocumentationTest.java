package com.bankpilot.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class OpenApiDocumentationTest {

    private static final String PROFILES = "/profiles";
    private static final String PROFILE = "/profiles/{profileId}";
    private static final String LINKS = "/profiles/{profileId}/linked-products";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;

    private JsonNode apiDocs() throws Exception {
        String json = mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(json);
    }

    private static List<String> textsOf(JsonNode array) {
        List<String> values = new ArrayList<>();
        array.forEach(node -> values.add(node.asText()));
        return values;
    }

    private static List<String> fieldNamesOf(JsonNode object) {
        List<String> names = new ArrayList<>();
        object.fieldNames().forEachRemaining(names::add);
        return names;
    }

    private static List<String> responseCodes(JsonNode operation) {
        return fieldNamesOf(operation.get("responses")).stream().sorted().toList();
    }

    private static JsonNode operation(JsonNode spec, String path, String method) {
        return spec.get("paths").get(path).get(method);
    }

    private static JsonNode responseSchema(JsonNode operation, String code) {
        JsonNode content = operation.get("responses").get(code).get("content");
        return content.elements().next().get("schema");
    }

    private static JsonNode requestSchema(JsonNode operation) {
        return operation.get("requestBody").get("content").get("application/json").get("schema");
    }

    private static void assertRequiresApiKey(JsonNode spec, JsonNode operation) {
        boolean operationLevel = operation.has("security") && operation.get("security").size() == 1
                && operation.get("security").get(0).has("ApiKeyAuth");
        boolean globalOnly = !operation.has("security") && spec.get("security").get(0).has("ApiKeyAuth");
        assertThat(operationLevel || globalOnly).as("operation requires ApiKeyAuth").isTrue();
    }

    @Test
    void apiDocsArePublicAndDescribeSecurityScheme() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.servers[0].url").value("/api/v1"))
                .andExpect(jsonPath("$.components.securitySchemes.ApiKeyAuth.type").value("apiKey"))
                .andExpect(jsonPath("$.components.securitySchemes.ApiKeyAuth.in").value("header"))
                .andExpect(jsonPath("$.components.securitySchemes.ApiKeyAuth.name").value("x-api-key"));
    }

    @Test
    void signUpIsDocumentedWithoutSecurityAndWithContractResponses() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/auth/signup'].post.operationId").value("signUp"))
                .andExpect(jsonPath("$.paths['/auth/signup'].post.security").isEmpty())
                .andExpect(jsonPath("$.paths['/auth/signup'].post.responses['201']").exists())
                .andExpect(jsonPath("$.paths['/auth/signup'].post.responses['400']").exists())
                .andExpect(jsonPath("$.paths['/auth/signup'].post.responses['409']").exists());
    }

    @Test
    void loginIsDocumentedWithoutSecurityAndWithContractResponses() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/auth/login'].post.operationId").value("logIn"))
                .andExpect(jsonPath("$.paths['/auth/login'].post.security").isEmpty())
                .andExpect(jsonPath("$.paths['/auth/login'].post.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/auth/login'].post.responses['400']").exists())
                .andExpect(jsonPath("$.paths['/auth/login'].post.responses['401']").exists());
    }

    @Test
    void meRequiresApiKeyAndDocumentsResponses() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/auth/me'].get.operationId").value("getCurrentUser"))
                .andExpect(jsonPath("$.paths['/auth/me'].get.security[0].ApiKeyAuth").exists())
                .andExpect(jsonPath("$.paths['/auth/me'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/auth/me'].get.responses['401']").exists());
    }

    @Test
    void schemasExposeContractFieldsOnly() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.components.schemas.AuthResponse.properties.userId").exists())
                .andExpect(jsonPath("$.components.schemas.AuthResponse.properties.userType").exists())
                .andExpect(jsonPath("$.components.schemas.AuthResponse.properties.username").exists())
                .andExpect(jsonPath("$.components.schemas.AuthResponse.properties.apiKey").exists())
                .andExpect(jsonPath("$.components.schemas.AuthResponse.properties.profileId").exists())
                .andExpect(jsonPath("$.components.schemas.User.properties.employeeId").exists())
                .andExpect(jsonPath("$.components.schemas.User.properties.profileId").exists())
                .andExpect(jsonPath("$.components.schemas.User.properties.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.Error.properties.code").exists())
                .andExpect(jsonPath("$.components.schemas.Error.properties.message").exists())
                .andExpect(jsonPath("$.components.schemas.SignUpRequest.properties.password").exists())
                .andExpect(jsonPath("$.components.schemas.SignUpRequest.properties.employeeId").exists())
                .andExpect(jsonPath("$.components.schemas.SignUpRequest.properties.employeeIdProvidedForEmployee")
                        .doesNotExist());
    }

    @Test
    void swaggerUiIsReachableWithoutKey() throws Exception {
        mockMvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    // ---- Customer Profile API (docs/api/01-customer-profile-api.yaml) ----

    @Test
    void profileOperationsMatchContractIdsMethodsSecurityAndResponses() throws Exception {
        JsonNode spec = apiDocs();
        JsonNode createProfile = operation(spec, PROFILES, "post");
        JsonNode getProfile = operation(spec, PROFILE, "get");
        JsonNode listLinks = operation(spec, LINKS, "get");
        JsonNode linkProduct = operation(spec, LINKS, "post");

        assertThat(createProfile.get("operationId").asText()).isEqualTo("createProfile");
        assertThat(getProfile.get("operationId").asText()).isEqualTo("getProfile");
        assertThat(listLinks.get("operationId").asText()).isEqualTo("listLinkedProducts");
        assertThat(linkProduct.get("operationId").asText()).isEqualTo("linkProduct");
        assertThat(fieldNamesOf(spec.get("paths").get(PROFILES))).containsExactly("post");
        assertThat(fieldNamesOf(spec.get("paths").get(PROFILE))).containsExactly("get");
        assertThat(fieldNamesOf(spec.get("paths").get(LINKS))).containsExactlyInAnyOrder("get", "post");

        assertThat(responseCodes(createProfile)).containsExactly("201", "400", "401");
        assertThat(responseCodes(getProfile)).containsExactly("200", "401", "404");
        assertThat(responseCodes(listLinks)).containsExactly("200", "401", "404");
        assertThat(responseCodes(linkProduct)).containsExactly("201", "400", "401", "404");

        for (JsonNode operation : List.of(createProfile, getProfile, listLinks, linkProduct)) {
            assertRequiresApiKey(spec, operation);
        }
    }

    @Test
    void profileOperationsReferenceContractSchemas() throws Exception {
        JsonNode spec = apiDocs();
        JsonNode createProfile = operation(spec, PROFILES, "post");
        JsonNode getProfile = operation(spec, PROFILE, "get");
        JsonNode listLinks = operation(spec, LINKS, "get");
        JsonNode linkProduct = operation(spec, LINKS, "post");

        assertThat(requestSchema(createProfile).get("$ref").asText()).endsWith("/CreateProfileRequest");
        assertThat(responseSchema(createProfile, "201").get("$ref").asText()).endsWith("/Profile");
        assertThat(responseSchema(getProfile, "200").get("$ref").asText()).endsWith("/Profile");
        assertThat(responseSchema(listLinks, "200").get("type").asText()).isEqualTo("array");
        assertThat(responseSchema(listLinks, "200").get("items").get("$ref").asText()).endsWith("/LinkedProduct");
        assertThat(requestSchema(linkProduct).get("$ref").asText()).endsWith("/LinkProductRequest");
        assertThat(responseSchema(linkProduct, "201").get("$ref").asText()).endsWith("/LinkedProduct");
        assertThat(responseSchema(createProfile, "400").get("$ref").asText()).endsWith("/Error");
        assertThat(responseSchema(getProfile, "404").get("$ref").asText()).endsWith("/Error");
        assertThat(responseSchema(linkProduct, "401").get("$ref").asText()).endsWith("/Error");
    }

    @Test
    void profileIdIsAUuidPathParameterAndProductTypeIsAnOptionalEnumQuery() throws Exception {
        JsonNode spec = apiDocs();
        JsonNode profileId = null;
        JsonNode productType = null;
        for (JsonNode parameter : operation(spec, LINKS, "get").get("parameters")) {
            if ("profileId".equals(parameter.get("name").asText())) {
                profileId = parameter;
            } else if ("productType".equals(parameter.get("name").asText())) {
                productType = parameter;
            }
        }

        assertThat(profileId).isNotNull();
        assertThat(profileId.get("in").asText()).isEqualTo("path");
        assertThat(profileId.get("required").asBoolean()).isTrue();
        assertThat(profileId.get("schema").get("format").asText()).isEqualTo("uuid");
        assertThat(productType).isNotNull();
        assertThat(productType.get("in").asText()).isEqualTo("query");
        assertThat(productType.path("required").asBoolean(false)).isFalse();
        assertThat(textsOf(productType.get("schema").get("enum"))).containsExactly("ACCOUNT", "LOAN", "CARD");

        JsonNode getProfileParam = operation(spec, PROFILE, "get").get("parameters").get(0);
        assertThat(getProfileParam.get("name").asText()).isEqualTo("profileId");
        assertThat(getProfileParam.get("schema").get("format").asText()).isEqualTo("uuid");
    }

    @Test
    void profileSchemasExposeContractFields() throws Exception {
        JsonNode schemas = apiDocs().get("components").get("schemas");

        JsonNode createRequest = schemas.get("CreateProfileRequest");
        assertThat(textsOf(createRequest.get("required"))).containsExactlyInAnyOrder("profileType", "name", "email",
                "phone");
        assertThat(textsOf(createRequest.get("properties").get("profileType").get("enum")))
                .containsExactly("INDIVIDUAL", "JOINT", "SMALL_BUSINESS");
        assertThat(createRequest.get("properties").get("email").get("format").asText()).isEqualTo("email");

        JsonNode profile = schemas.get("Profile").get("properties");
        assertThat(fieldNamesOf(profile)).containsExactlyInAnyOrder("profileId", "profileType", "name", "email",
                "phone", "tier", "createdAt");
        assertThat(profile.get("profileId").get("format").asText()).isEqualTo("uuid");
        assertThat(profile.get("createdAt").get("format").asText()).isEqualTo("date-time");
        assertThat(textsOf(profile.get("tier").get("enum"))).containsExactly("STANDARD", "PREMIUM");
        assertThat(textsOf(profile.get("profileType").get("enum")))
                .containsExactly("INDIVIDUAL", "JOINT", "SMALL_BUSINESS");

        JsonNode linkRequest = schemas.get("LinkProductRequest");
        assertThat(textsOf(linkRequest.get("required"))).containsExactlyInAnyOrder("productType", "productNumber");
        assertThat(textsOf(linkRequest.get("properties").get("productType").get("enum")))
                .containsExactly("ACCOUNT", "LOAN", "CARD");

        JsonNode linked = schemas.get("LinkedProduct").get("properties");
        assertThat(fieldNamesOf(linked)).containsExactlyInAnyOrder("linkId", "profileId", "productType",
                "productNumber", "applicationId", "status", "balance", "currency");
        assertThat(linked.get("linkId").get("format").asText()).isEqualTo("uuid");
        assertThat(linked.get("applicationId").get("format").asText()).isEqualTo("uuid");
        // The generated document is OpenAPI 3.1, where nullable is expressed as a type union with "null".
        assertThat(textsOf(linked.get("applicationId").get("type"))).containsExactlyInAnyOrder("string", "null");
        assertThat(linked.get("balance").get("type").asText()).isEqualTo("number");
        assertThat(linked.get("balance").get("format").asText()).isEqualTo("double");
        assertThat(textsOf(linked.get("status").get("enum"))).containsExactly("ACTIVE", "CLOSED");
        assertThat(textsOf(linked.get("productType").get("enum"))).containsExactly("ACCOUNT", "LOAN", "CARD");
    }
}
