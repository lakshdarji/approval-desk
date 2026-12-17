package io.github.lakshdarji.approvals;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import io.github.lakshdarji.approvals.request.ApprovalRequestRepository;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Every test goes through HTTP and security to a real PostgreSQL and Redis. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(LocalServers.class)
@ActiveProfiles("demo")
class ApprovalDeskTests {
    static final String MANAGER = "maya@birch.example", SECOND_MANAGER = "owen@birch.example",
            EMPLOYEE = "priya@birch.example", COLLEAGUE = "tom@birch.example", OTHER_COMPANY = "daniel@harbour.example";
    static final String LUNCH = """
            {"type":"EXPENSE","title":"Team lunch","amount":84.50}""";

    @Autowired MockMvc mvc;
    @Autowired JsonMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired CacheManager caches;
    @Autowired ApprovalRequestRepository requests;
    @Value("${app.demo.password}") String password;

    @Nested
    class SigningIn {
        @Test
        void wrongPasswordAndUnknownEmailLookTheSame() throws Exception {
            for (String email : List.of(EMPLOYEE, "nobody@birch.example")) {
                mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                                .content(json.writeValueAsString(Map.of("email", email, "password", "wrong"))))
                        .andExpect(status().isUnauthorized())
                        .andExpect(jsonPath("$.detail").value("Email or password is incorrect."));
            }
        }

        @Test
        void apiNeedsAValidToken() throws Exception {
            mvc.perform(get("/api/requests")).andExpect(status().isUnauthorized());
            String token = token(EMPLOYEE);
            String tampered = token.substring(0, token.lastIndexOf('.') + 1) + "A".repeat(43);
            mvc.perform(get("/api/requests").header("Authorization", "Bearer " + tampered)).andExpect(status().isUnauthorized());
        }
    }

    @Nested
    class KeepingCompaniesApart {
        @Test
        void anotherCompanysManagerCannotSeeOrDecideARequest() throws Exception {
            String id = submit(EMPLOYEE, LUNCH);
            call(OTHER_COMPANY, get("/api/requests/" + id)).andExpect(status().isNotFound());
            call(OTHER_COMPANY, decision(id, "approve", null)).andExpect(status().isNotFound());
            call(MANAGER, get("/api/requests/" + id)).andExpect(jsonPath("$.status").value("PENDING"));
        }

        @Test
        void listsHoldOnlyTheCallersCompany() throws Exception {
            for (String manager : List.of(MANAGER, OTHER_COMPANY)) {
                long expected = jdbc.queryForObject("""
                        select count(*) from approval_request r join app_user u on u.company_id = r.company_id where u.email = ?""", Long.class, manager);
                call(manager, get("/api/requests")).andExpect(jsonPath("$.total").value(expected));
            }
        }

        @Test
        void codeWithNoSignedInUserSeesNothing() {
            assertThat(requests.count()).isZero();
        }

        @Test
        void dashboardsAreCachedPerCompany() throws Exception {
            JsonNode ours = body(call(MANAGER, get("/api/dashboard")));
            JsonNode theirs = body(call(OTHER_COMPANY, get("/api/dashboard")));
            assertThat(ours.get("approvedExpenses")).isNotEqualTo(theirs.get("approvedExpenses"));
        }
    }

    @Nested
    class Deciding {
        @Test
        void managerApprovesAndTheRequesterSeesIt() throws Exception {
            String id = submit(EMPLOYEE, LUNCH);
            call(MANAGER, decision(id, "approve", "Enjoy")).andExpect(status().isOk());
            call(EMPLOYEE, get("/api/requests/" + id))
                    .andExpect(jsonPath("$.status").value("APPROVED"))
                    .andExpect(jsonPath("$.decidedBy.name").value("Maya Chen"))
                    .andExpect(jsonPath("$.decisionNote").value("Enjoy"));
        }

        @Test
        void employeesCannotDecide() throws Exception {
            String id = submit(EMPLOYEE, LUNCH);
            call(EMPLOYEE, decision(id, "approve", null)).andExpect(status().isForbidden());
            call(EMPLOYEE, get("/api/dashboard")).andExpect(status().isForbidden());
        }

        @Test
        void managersCannotDecideTheirOwnRequest() throws Exception {
            String id = submit(MANAGER, LUNCH);
            call(MANAGER, decision(id, "approve", null)).andExpect(status().isForbidden());
            call(SECOND_MANAGER, decision(id, "approve", null)).andExpect(status().isOk());
        }

        @Test
        void rejectingNeedsAReason() throws Exception {
            String id = submit(EMPLOYEE, LUNCH);
            call(MANAGER, decision(id, "reject", " ")).andExpect(status().isBadRequest());
            call(MANAGER, decision(id, "reject", "Over the limit")).andExpect(jsonPath("$.status").value("REJECTED"));
        }

        @Test
        void twoManagersAtOnceProduceOneDecision() throws Exception {
            String id = submit(EMPLOYEE, LUNCH), first = token(MANAGER), second = token(SECOND_MANAGER);
            var start = new CyclicBarrier(2);
            var pool = Executors.newFixedThreadPool(2);
            try {
                Future<Integer> approve = pool.submit(() -> decideTogether(start, id, "approve", first));
                Future<Integer> reject = pool.submit(() -> decideTogether(start, id, "reject", second));
                assertThat(List.of(approve.get(), reject.get())).containsExactlyInAnyOrder(200, 409);
            } finally {
                pool.shutdownNow();
            }
        }

        private int decideTogether(CyclicBarrier start, String id, String verb, String token) throws Exception {
            start.await();
            return mvc.perform(decision(id, verb, "Note").header("Authorization", "Bearer " + token)).andReturn().getResponse().getStatus();
        }
    }

    @Nested
    class Submitting {
        @Test
        void employeesCannotSeeEachOthersRequests() throws Exception {
            String id = submit(EMPLOYEE, LUNCH);
            call(COLLEAGUE, get("/api/requests/" + id)).andExpect(status().isNotFound());
            call(COLLEAGUE, get("/api/requests?size=100")).andExpect(jsonPath("$.items[?(@.requester.name != 'Tom Alvarez')]").isEmpty());
        }

        @Test
        void incompleteRequestsAreRefused() throws Exception {
            for (String bad : List.of(
                    "{\"type\":\"EXPENSE\",\"title\":\"No amount\"}",
                    "{\"type\":\"EXPENSE\",\"title\":\"Negative\",\"amount\":-5}",
                    "{\"type\":\"LEAVE\",\"title\":\"No dates\"}",
                    "{\"type\":\"LEAVE\",\"title\":\"Backwards\",\"startDate\":\"2030-05-10\",\"endDate\":\"2030-05-01\"}",
                    "{\"type\":\"LEAVE\",\"title\":\" \",\"startDate\":\"2030-05-01\",\"endDate\":\"2030-05-02\"}")) {
                call(EMPLOYEE, post("/api/requests").contentType(MediaType.APPLICATION_JSON).content(bad)).andExpect(status().isBadRequest());
            }
        }

        @Test
        void onlyTheRequesterCancelsAndOnlyWhilePending() throws Exception {
            String id = submit(EMPLOYEE, LUNCH);
            call(MANAGER, post("/api/requests/" + id + "/cancel")).andExpect(status().isForbidden());
            call(EMPLOYEE, post("/api/requests/" + id + "/cancel")).andExpect(jsonPath("$.status").value("CANCELLED"));
            call(EMPLOYEE, post("/api/requests/" + id + "/cancel")).andExpect(status().isConflict());
        }
    }

    @Test
    void dashboardIsCachedUntilSomethingChanges() throws Exception {
        UUID company = jdbc.queryForObject("select company_id from app_user where email = ?", UUID.class, MANAGER);
        long before = body(call(MANAGER, get("/api/dashboard"))).get("pending").asLong();
        assertThat(caches.getCache("dashboard").get(company)).isNotNull();

        String id = submit(EMPLOYEE, LUNCH);
        assertThat(caches.getCache("dashboard").get(company)).isNull();
        assertThat(body(call(MANAGER, get("/api/dashboard"))).get("pending").asLong()).isEqualTo(before + 1);

        call(MANAGER, decision(id, "approve", null));
        assertThat(body(call(MANAGER, get("/api/dashboard"))).get("pending").asLong()).isEqualTo(before);
    }

    private String token(String email) throws Exception {
        var result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", email, "password", password)))).andExpect(status().isOk());
        return body(result).get("token").asString();
    }

    private ResultActions call(String email, MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header("Authorization", "Bearer " + token(email)));
    }

    private String submit(String email, String body) throws Exception {
        var result = call(email, post("/api/requests").contentType(MediaType.APPLICATION_JSON).content(body));
        return body(result.andExpect(status().isCreated())).get("id").asString();
    }

    private MockHttpServletRequestBuilder decision(String id, String verb, String note) {
        return post("/api/requests/" + id + "/" + verb).contentType(MediaType.APPLICATION_JSON)
                .content(note == null ? "{}" : json.writeValueAsString(Map.of("note", note)));
    }

    private JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }
}
