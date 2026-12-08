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

    // ---- Loan Application API (docs/api/02-loan-application-api.yaml) ----

    private static final String LOAN_PRODUCTS = "/loan-products";
    private static final String ANALYZE = "/loan-needs/analyze";
    private static final String APPLICATIONS = "/loan-applications";
    private static final String SUBMIT = "/loan-applications/{applicationId}/submit";
    private static final String DOCUMENTS = "/loan-applications/{applicationId}/documents";
    private static final List<String> DOCUMENT_TYPES = List.of("ID_PROOF", "ADDRESS_PROOF", "SALARY_SLIP",
            "BANK_STATEMENT", "OTHER");

    @Test
    void loanOperationsMatchContractIdsMethodsSecurityAndResponses() throws Exception {
        JsonNode spec = apiDocs();
        JsonNode list = operation(spec, LOAN_PRODUCTS, "get");
        JsonNode analyze = operation(spec, ANALYZE, "post");
        JsonNode create = operation(spec, APPLICATIONS, "post");
        JsonNode submit = operation(spec, SUBMIT, "post");
        JsonNode upload = operation(spec, DOCUMENTS, "post");

        assertThat(list.get("operationId").asText()).isEqualTo("listLoanProducts");
        assertThat(analyze.get("operationId").asText()).isEqualTo("analyzeLoanNeed");
        assertThat(create.get("operationId").asText()).isEqualTo("createLoanApplication");
        assertThat(submit.get("operationId").asText()).isEqualTo("submitLoanApplication");
        assertThat(upload.get("operationId").asText()).isEqualTo("uploadDocument");
        assertThat(fieldNamesOf(spec.get("paths").get(LOAN_PRODUCTS))).containsExactly("get");
        assertThat(fieldNamesOf(spec.get("paths").get(ANALYZE))).containsExactly("post");
        assertThat(fieldNamesOf(spec.get("paths").get(APPLICATIONS))).containsExactly("post");
        assertThat(fieldNamesOf(spec.get("paths").get(SUBMIT))).containsExactly("post");
        assertThat(fieldNamesOf(spec.get("paths").get(DOCUMENTS))).containsExactly("post");

        assertThat(responseCodes(list)).containsExactly("200", "401");
        assertThat(responseCodes(analyze)).containsExactly("200", "400", "401");
        assertThat(responseCodes(create)).containsExactly("201", "400", "401", "404");
        assertThat(responseCodes(submit)).containsExactly("200", "401", "404", "409");
        assertThat(responseCodes(upload)).containsExactly("201", "400", "401", "404");

        for (JsonNode operation : List.of(list, analyze, create, submit, upload)) {
            assertRequiresApiKey(spec, operation);
        }
    }

    @Test
    void statusPriorityAndNotificationPathsAreDocumentedWithContractOperationIds() throws Exception {
        JsonNode spec = apiDocs();

        assertThat(operation(spec, "/loan-applications/{applicationId}/status", "get").get("operationId").asText())
                .isEqualTo("getApplicationStatus");
        assertThat(operation(spec, "/loan-applications/{applicationId}/priority", "put").get("operationId")
                .asText()).isEqualTo("setApplicationPriority");
        assertThat(operation(spec, "/profiles/{profileId}/notifications", "get").get("operationId").asText())
                .isEqualTo("listNotifications");
        assertThat(operation(spec, "/notifications/{notificationId}/read", "put").get("operationId").asText())
                .isEqualTo("markNotificationRead");
    }

    @Test
    void loanOperationsReferenceContractSchemas() throws Exception {
        JsonNode spec = apiDocs();
        JsonNode list = operation(spec, LOAN_PRODUCTS, "get");
        JsonNode analyze = operation(spec, ANALYZE, "post");
        JsonNode create = operation(spec, APPLICATIONS, "post");
        JsonNode submit = operation(spec, SUBMIT, "post");
        JsonNode upload = operation(spec, DOCUMENTS, "post");

        assertThat(responseSchema(list, "200").get("type").asText()).isEqualTo("array");
        assertThat(responseSchema(list, "200").get("items").get("$ref").asText()).endsWith("/LoanProduct");
        assertThat(requestSchema(analyze).get("$ref").asText()).endsWith("/AnalyzeNeedRequest");
        assertThat(responseSchema(analyze, "200").get("$ref").asText()).endsWith("/NeedAnalysis");
        assertThat(requestSchema(create).get("$ref").asText()).endsWith("/CreateLoanApplicationRequest");
        assertThat(responseSchema(create, "201").get("$ref").asText()).endsWith("/LoanApplication");
        assertThat(responseSchema(submit, "200").get("$ref").asText()).endsWith("/LoanApplication");
        assertThat(responseSchema(upload, "201").get("$ref").asText()).endsWith("/Document");
        for (JsonNode operation : List.of(list, analyze, create, submit, upload)) {
            assertThat(responseSchema(operation, "401").get("$ref").asText()).endsWith("/Error");
        }
        assertThat(responseSchema(create, "404").get("$ref").asText()).endsWith("/Error");
        assertThat(responseSchema(submit, "409").get("$ref").asText()).endsWith("/Error");
    }

    @Test
    void categoryIsAnOptionalEnumQueryAndApplicationIdIsAUuidPathParameter() throws Exception {
        JsonNode spec = apiDocs();

        JsonNode category = operation(spec, LOAN_PRODUCTS, "get").get("parameters").get(0);
        assertThat(category.get("name").asText()).isEqualTo("category");
        assertThat(category.get("in").asText()).isEqualTo("query");
        assertThat(category.path("required").asBoolean(false)).isFalse();
        assertThat(textsOf(category.get("schema").get("enum")))
                .containsExactly("HOME", "PERSONAL", "BUSINESS", "VEHICLE", "EDUCATION");

        for (String path : List.of(SUBMIT, DOCUMENTS)) {
            JsonNode applicationId = null;
            for (JsonNode parameter : operation(spec, path, "post").get("parameters")) {
                if ("applicationId".equals(parameter.get("name").asText())) {
                    applicationId = parameter;
                }
            }
            assertThat(applicationId).as(path).isNotNull();
            assertThat(applicationId.get("in").asText()).isEqualTo("path");
            assertThat(applicationId.get("required").asBoolean()).isTrue();
            assertThat(applicationId.get("schema").get("format").asText()).isEqualTo("uuid");
        }
    }

    @Test
    void uploadIsMultipartWithRequiredDocumentTypeAndBinaryFile() throws Exception {
        JsonNode spec = apiDocs();
        JsonNode content = operation(spec, DOCUMENTS, "post").get("requestBody").get("content");

        assertThat(fieldNamesOf(content)).containsExactly("multipart/form-data");
        JsonNode schema = content.get("multipart/form-data").get("schema");
        JsonNode properties = schema.get("properties");
        assertThat(fieldNamesOf(properties)).containsExactlyInAnyOrder("documentType", "file");
        assertThat(textsOf(schema.get("required"))).containsExactlyInAnyOrder("documentType", "file");
        assertThat(properties.get("file").get("type").asText()).isEqualTo("string");
        assertThat(properties.get("file").get("format").asText()).isEqualTo("binary");
        JsonNode documentType = properties.get("documentType");
        JsonNode enumValues = documentType.has("enum") ? documentType.get("enum")
                : spec.get("components").get("schemas").get("DocumentType").get("enum");
        assertThat(textsOf(enumValues)).containsExactlyElementsOf(DOCUMENT_TYPES);
    }

    @Test
    void loanSchemasExposeContractFieldsRequiredListsAndEnums() throws Exception {
        JsonNode schemas = apiDocs().get("components").get("schemas");

        JsonNode product = schemas.get("LoanProduct").get("properties");
        assertThat(fieldNamesOf(product)).containsExactlyInAnyOrder("productId", "name", "category", "minAmount",
                "maxAmount", "interestRateFrom", "interestRateTo", "processingFeePercent", "prepaymentTerms",
                "collateralRequired", "minMonthlyIncome", "requiredDocuments");
        assertThat(textsOf(product.get("category").get("enum")))
                .containsExactly("HOME", "PERSONAL", "BUSINESS", "VEHICLE", "EDUCATION");
        assertThat(product.get("minAmount").get("type").asText()).isEqualTo("number");
        assertThat(product.get("collateralRequired").get("type").asText()).isEqualTo("boolean");
        assertThat(product.get("requiredDocuments").get("type").asText()).isEqualTo("array");
        assertThat(textsOf(product.get("requiredDocuments").get("items").get("enum")))
                .containsExactlyElementsOf(DOCUMENT_TYPES);

        JsonNode analyzeRequest = schemas.get("AnalyzeNeedRequest");
        assertThat(textsOf(analyzeRequest.get("required"))).containsExactlyInAnyOrder("profileId", "description");
        assertThat(fieldNamesOf(analyzeRequest.get("properties"))).containsExactlyInAnyOrder("profileId",
                "description", "monthlyIncome", "requestedAmount");
        assertThat(analyzeRequest.get("properties").get("profileId").get("format").asText()).isEqualTo("uuid");

        JsonNode analysis = schemas.get("NeedAnalysis").get("properties");
        assertThat(fieldNamesOf(analysis)).containsExactlyInAnyOrder("suggestedCategory", "suggestedProduct",
                "requiredDocuments", "eligibility", "estimatedOffer", "reasons");
        assertThat(textsOf(analysis.get("eligibility").get("enum")))
                .containsExactly("LIKELY_ELIGIBLE", "MAYBE_ELIGIBLE", "NOT_ELIGIBLE");
        assertThat(analysis.get("reasons").get("items").get("type").asText()).isEqualTo("string");
        JsonNode offer = schemas.get("EstimatedOffer").get("properties");
        assertThat(fieldNamesOf(offer)).containsExactlyInAnyOrder("amount", "interestRate", "tenureMonths", "emi");
        assertThat(offer.get("tenureMonths").get("type").asText()).isEqualTo("integer");

        JsonNode createRequest = schemas.get("CreateLoanApplicationRequest");
        assertThat(textsOf(createRequest.get("required")))
                .containsExactlyInAnyOrder("profileId", "productId", "requestedAmount", "tenureMonths");
        assertThat(fieldNamesOf(createRequest.get("properties"))).containsExactlyInAnyOrder("profileId",
                "productId", "requestedAmount", "tenureMonths", "purpose");
        assertThat(createRequest.get("properties").get("tenureMonths").get("type").asText()).isEqualTo("integer");

        JsonNode application = schemas.get("LoanApplication").get("properties");
        assertThat(fieldNamesOf(application)).containsExactlyInAnyOrder("applicationId", "profileId", "productId",
                "requestedAmount", "tenureMonths", "purpose", "status", "loanAccountNumber", "requiredDocuments",
                "createdAt");
        assertThat(application.get("applicationId").get("format").asText()).isEqualTo("uuid");
        assertThat(application.get("createdAt").get("format").asText()).isEqualTo("date-time");
        assertThat(textsOf(application.get("status").get("enum"))).containsExactly("DRAFT", "SUBMITTED",
                "UNDER_REVIEW", "APPROVED", "REJECTED", "DISBURSED");
        // The generated document is OpenAPI 3.1, where nullable is expressed as a type union with "null".
        assertThat(textsOf(application.get("loanAccountNumber").get("type")))
                .containsExactlyInAnyOrder("string", "null");

        JsonNode document = schemas.get("Document").get("properties");
        assertThat(fieldNamesOf(document)).containsExactlyInAnyOrder("documentId", "applicationId", "documentType",
                "fileName", "validationStatus", "uploadedAt");
        assertThat(document.get("documentId").get("format").asText()).isEqualTo("uuid");
        assertThat(document.get("uploadedAt").get("format").asText()).isEqualTo("date-time");
        assertThat(textsOf(document.get("documentType").get("enum"))).containsExactlyElementsOf(DOCUMENT_TYPES);
        assertThat(textsOf(document.get("validationStatus").get("enum")))
                .containsExactly("PENDING", "VALID", "INVALID", "NEEDS_REVIEW");
    }
}
