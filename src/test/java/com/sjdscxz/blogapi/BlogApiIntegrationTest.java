package com.sjdscxz.blogapi;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Set;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:test;DB_CLOSE_DELAY=-1;MODE=PostgreSQL")
class BlogApiIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    private String registerAndGetToken(String username) throws Exception {
        var body = mapper.writeValueAsString(new AuthController.RegisterRequest(username, "Passw0rd!"));
        MvcResult res = mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn();
        var resp = mapper.readValue(res.getResponse().getContentAsString(), AuthController.TokenResponse.class);
        return resp.token();
    }

    @Test
    void publicListReturnsEmptyPage() throws Exception {
        mvc.perform(get("/api/posts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void unauthenticatedCreateIsRejected() throws Exception {
        String body = mapper.writeValueAsString(new PostController.PostRequest("t", "b", Set.of()));
        mvc.perform(post("/api/posts").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void registerLoginAndCreatePostFlow() throws Exception {
        String token = registerAndGetToken("alice");

        String postBody = mapper.writeValueAsString(
                new PostController.PostRequest("Hello", "First post body", Set.of("intro")));
        mvc.perform(post("/api/posts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(postBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Hello"));

        mvc.perform(get("/api/posts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Hello"));
    }

    @Test
    void duplicateRegistrationReturns409() throws Exception {
        registerAndGetToken("bob");
        String body = mapper.writeValueAsString(
                new AuthController.RegisterRequest("bob", "Passw0rd!"));
        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void loginWithBadCredentialsReturns401() throws Exception {
        registerAndGetToken("carol");
        String body = mapper.writeValueAsString(
                new AuthController.LoginRequest("carol", "wrong-password"));
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getMissingPostReturns404() throws Exception {
        mvc.perform(get("/api/posts/9999")).andExpect(status().isNotFound());
    }

    @Test
    void searchByQueryWorks() throws Exception {
        String token = registerAndGetToken("dan");
        String postBody = mapper.writeValueAsString(
                new PostController.PostRequest("Spring tutorial", "Learn Spring Boot", Set.of("java")));
        mvc.perform(post("/api/posts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(postBody))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/posts?q=spring"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Spring tutorial"));
    }

    @Test
    void deleteRequiresAdminRole() throws Exception {
        String token = registerAndGetToken("eve");
        mvc.perform(delete("/api/posts/1").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void actuatorHealthIsPublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void swaggerUiIsReachable() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }
}
