package com.bankpilot.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class OpenApiDocumentationTest {

    @Autowired
    private MockMvc mockMvc;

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
}
