package org.example;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(SalesIntegrationTest.TimeConfig.class)
class SalesIntegrationTest {
    static final UUID OWNER = UUID.fromString("11111111-1111-1111-1111-111111111111");
    static final UUID SHOP = UUID.fromString("22222222-2222-2222-2222-222222222222");
    static final UUID OTHER_OWNER = UUID.fromString("33333333-3333-3333-3333-333333333333");
    static final UUID OTHER_SHOP = UUID.fromString("44444444-4444-4444-4444-444444444444");
    static final UUID ADMIN = UUID.fromString("55555555-5555-5555-5555-555555555555");
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean JwtDecoder decoder;

    @TestConfiguration
    static class TimeConfig {
        @Bean @Primary Clock testClock() {
            return Clock.fixed(Instant.parse("2026-11-28T20:00:00Z"), ZoneOffset.UTC);
        }
    }

    @BeforeEach
    void seed() {
        for (String table : List.of("admin_audit", "platform_admin", "sale_line", "sale", "menu_item", "membership", "shop")) {
            jdbc.update("DELETE FROM sales_book." + table);
        }
        jdbc.update("INSERT INTO sales_book.shop(id,name) VALUES (?,?), (?,?)",
                SHOP, "Test coffee shop", OTHER_SHOP, "Other shop");
        jdbc.update("INSERT INTO sales_book.membership(user_id,shop_id) VALUES (?,?), (?,?)",
                OWNER, SHOP, OTHER_OWNER, OTHER_SHOP);
    }

    RequestPostProcessor owner() { return request -> {
        request.addHeader("X-Shop-Id", SHOP.toString());
        return jwt().jwt(j -> j.subject(OWNER.toString())).postProcessRequest(request);
    }; }
    RequestPostProcessor other() { return request -> {
        request.addHeader("X-Shop-Id", OTHER_SHOP.toString());
        return jwt().jwt(j -> j.subject(OTHER_OWNER.toString())).postProcessRequest(request);
    }; }

    JsonNode item(String name, String price) throws Exception {
        return json.readTree(mvc.perform(post("/api/menu").with(owner()).contentType("application/json")
                .content(json.writeValueAsString(Map.of("name", name, "price", price, "active", true, "version", 0))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    String payload(UUID request, JsonNode item, int quantity) throws Exception {
        return json.writeValueAsString(Map.of("requestId", request, "lines",
                List.of(Map.of("itemId", item.get("id").asText(), "quantity", quantity,
                        "version", item.get("version").asLong()))));
    }

    JsonNode save(String body) throws Exception {
        return json.readTree(mvc.perform(post("/api/sales").with(owner())
                .contentType("application/json").content(body)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }

    @Test
    void exactTotalsSnapshotsRetriesAndVoids() throws Exception {
        JsonNode coffee = item("Coffee", "10.10");
        JsonNode pastry = item("Pastry", "0.20");
        String body = json.writeValueAsString(Map.of("requestId", UUID.randomUUID(), "lines", List.of(
                Map.of("itemId", coffee.get("id").asText(), "quantity", 3, "version", 0),
                Map.of("itemId", pastry.get("id").asText(), "quantity", 2, "version", 0))));
        JsonNode sale = save(body);
        assertThat(sale.get("total").asText()).isEqualTo("30.70");
        assertThat(save(body).get("id")).isEqualTo(sale.get("id"));
        mvc.perform(put("/api/menu/" + coffee.get("id").asText()).with(owner())
                .contentType("application/json").content("""
                {"name":"Renamed","price":"99.99","active":false,"version":0}
                """)).andExpect(status().isOk());
        JsonNode history = json.readTree(mvc.perform(get("/api/sales/" + sale.get("id").asText()).with(owner()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(history.get("lines").get(0).get("name").asText()).isEqualTo("Coffee");
        assertThat(history.get("lines").get(0).get("unitPrice").asText()).isEqualTo("10.10");
        assertThat(save(body).get("id")).isEqualTo(sale.get("id"));
        String voidUrl = "/api/sales/" + sale.get("id").asText() + "/void";
        mvc.perform(post(voidUrl).with(owner()).contentType("application/json").content("""
                {"reason":"Wrong purchase"}
                """)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("VOIDED"));
        mvc.perform(post(voidUrl).with(owner()).contentType("application/json").content("""
                {"reason":"Wrong purchase"}
                """)).andExpect(status().isOk());
        mvc.perform(post(voidUrl).with(owner()).contentType("application/json").content("""
                {"reason":"Different reason"}
                """)).andExpect(status().isConflict());
        mvc.perform(get("/api/sales").with(owner())).andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value("0.00"))
                .andExpect(jsonPath("$.completedCount").value(0))
                .andExpect(jsonPath("$.sales.length()").value(1))
                .andExpect(jsonPath("$.date").value("2026-11-29"));
        assertThat(jdbc.queryForObject("SELECT voided_by FROM sales_book.sale", UUID.class)).isEqualTo(OWNER);
    }

    @Test
    void stalePricesRejectAtomicallyAndRequestIdsBindPayload() throws Exception {
        JsonNode item = item("Coffee", "5.00");
        UUID request = UUID.randomUUID();
        String body = payload(request, item, 1);
        save(body);
        mvc.perform(post("/api/sales").with(owner()).contentType("application/json")
                .content(payload(request, item, 2))).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REQUEST_REUSED"));
        mvc.perform(put("/api/menu/" + item.get("id").asText()).with(owner())
                .contentType("application/json").content("""
                {"name":"Coffee","price":"6.00","active":true,"version":0}
                """)).andExpect(status().isOk());
        mvc.perform(post("/api/sales").with(owner()).contentType("application/json")
                .content(payload(UUID.randomUUID(), item, 1))).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STALE_MENU"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM sales_book.sale", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM sales_book.sale_line", Integer.class)).isEqualTo(1);
    }

    @Test
    void rejectsInvalidInputsAndCrossShopAccess() throws Exception {
        JsonNode item = item("Coffee", "5.00");
        String valid = payload(UUID.randomUUID(), item, 1);
        JsonNode sale = save(valid);
        mvc.perform(get("/api/menu")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/shop").header("X-Shop-Id", SHOP).with(jwt().jwt(j -> j.subject("not-a-uuid"))))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/shop").header("X-Shop-Id", SHOP).with(jwt().jwt(j -> j.claims(c -> c.remove("sub")))))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/shop").header("X-Shop-Id", SHOP).with(jwt().jwt(j -> j.subject(UUID.randomUUID().toString()))))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/sales/" + sale.get("id").asText()).with(other())).andExpect(status().isNotFound());
        mvc.perform(get("/api/sales").with(other())).andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value("0.00"));
        mvc.perform(post("/api/sales").with(other()).contentType("application/json").content(valid))
                .andExpect(status().isNotFound());
        for (int quantity : List.of(0, -1, 1000)) {
            mvc.perform(post("/api/sales").with(owner()).contentType("application/json")
                    .content(payload(UUID.randomUUID(), item, quantity))).andExpect(status().isBadRequest());
        }
        mvc.perform(post("/api/menu").with(owner()).contentType("application/json").content("""
                {"name":"Bad","price":"1.001","active":true}
                """)).andExpect(status().isBadRequest());
        mvc.perform(post("/api/sales/" + sale.get("id").asText() + "/void").with(owner())
                .contentType("application/json").content("{\"reason\":\"  \"}"))
                .andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM sales_book.sale", Integer.class)).isEqualTo(1);
    }

    @Test
    void duplicateLinesAndPartiallyInvalidSalesRollback() throws Exception {
        JsonNode item = item("Coffee", "1.00");
        Map<String, Object> line = Map.of("itemId", item.get("id").asText(), "quantity", 1, "version", 0);
        mvc.perform(post("/api/sales").with(owner()).contentType("application/json")
                .content(json.writeValueAsString(Map.of("requestId", UUID.randomUUID(), "lines", List.of(line, line)))))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/sales").with(owner()).contentType("application/json")
                .content(json.writeValueAsString(Map.of("requestId", UUID.randomUUID(), "lines", List.of(
                        line, Map.of("itemId", UUID.randomUUID(), "quantity", 1, "version", 0))))))
                .andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM sales_book.sale", Integer.class)).isZero();
    }

    @Test
    void fixedFourHourBoundaryIncludesExactlyOneLocalDay() throws Exception {
        JsonNode item = item("Coffee", "1.00");
        JsonNode prior = save(payload(UUID.randomUUID(), item, 1));
        jdbc.update("UPDATE sales_book.sale SET created_at = ? WHERE id = ?",
                OffsetDateTime.parse("2026-11-28T19:59:59Z"), UUID.fromString(prior.get("id").asText()));
        save(payload(UUID.randomUUID(), item, 2));
        JsonNode next = save(payload(UUID.randomUUID(), item, 3));
        jdbc.update("UPDATE sales_book.sale SET created_at = ? WHERE id = ?",
                OffsetDateTime.parse("2026-11-29T20:00:00Z"), UUID.fromString(next.get("id").asText()));
        mvc.perform(get("/api/sales").with(owner())).andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value("2026-11-29"))
                .andExpect(jsonPath("$.total").value("2.00"))
                .andExpect(jsonPath("$.sales.length()").value(1));
    }

    @Test
    void concurrentRetriesCreateOneSale() throws Exception {
        String body = payload(UUID.randomUUID(), item("Coffee", "1.00"), 1);
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Callable<String> task = () -> save(body).get("id").asText();
            List<Future<String>> results = executor.invokeAll(List.of(task, task));
            assertThat(results.get(0).get()).isEqualTo(results.get(1).get());
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM sales_book.sale", Integer.class)).isEqualTo(1);
    }

    @Test
    void platformAdminManagesShopsAndMembershipsWithoutAccessToSales() throws Exception {
        jdbc.update("INSERT INTO sales_book.platform_admin(user_id) VALUES (?)", ADMIN);
        RequestPostProcessor admin = jwt().jwt(j -> j.subject(ADMIN.toString()));
        mvc.perform(get("/api/account").with(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.platformAdmin").value(true)).andExpect(jsonPath("$.shops.length()").value(0));
        mvc.perform(get("/api/admin/shops").with(owner())).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/shops").with(owner()).contentType("application/json")
                .content("{\"name\":\"Forbidden\"}")).andExpect(status().isForbidden());
        mvc.perform(get("/api/menu").with(admin).header("X-Shop-Id", SHOP)).andExpect(status().isForbidden());
        JsonNode created = json.readTree(mvc.perform(post("/api/admin/shops").with(admin)
                .contentType("application/json").content("{\"name\":\"New location\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        String id = created.get("id").asText();
        mvc.perform(put("/api/admin/shops/" + id).with(admin).contentType("application/json")
                .content("{\"name\":\"Renamed location\"}")).andExpect(status().isOk());
        String assign = "{\"userId\":\"" + OWNER + "\"}";
        mvc.perform(post("/api/admin/shops/" + id + "/members").with(admin).contentType("application/json")
                .content(assign)).andExpect(status().isOk());
        mvc.perform(post("/api/admin/shops/" + id + "/members").with(admin).contentType("application/json")
                .content(assign)).andExpect(status().isConflict());
        mvc.perform(post("/api/admin/shops/" + id + "/members").with(admin).contentType("application/json")
                .content("{\"userId\":\"invalid\"}")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/account").with(owner())).andExpect(jsonPath("$.shops.length()").value(2));
        mvc.perform(get("/api/admin/shops/" + id + "/members").with(admin))
                .andExpect(jsonPath("$[0].userId").value(OWNER.toString()));
        mvc.perform(delete("/api/admin/shops/" + id + "/members/" + OWNER).with(owner())).andExpect(status().isForbidden());
        mvc.perform(delete("/api/admin/shops/" + id + "/members/" + OWNER).with(admin)).andExpect(status().isOk());
        mvc.perform(get("/api/menu").header("X-Shop-Id", id)
                .with(jwt().jwt(j -> j.subject(OWNER.toString())))).andExpect(status().isForbidden());
        mvc.perform(get("/api/account").with(owner())).andExpect(jsonPath("$.shops.length()").value(1));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM sales_book.admin_audit", Integer.class)).isEqualTo(4);
    }

    @Test
    void shopHeaderCannotBypassMembership() throws Exception {
        mvc.perform(get("/api/menu").header("X-Shop-Id", OTHER_SHOP)
                .with(jwt().jwt(j -> j.subject(OWNER.toString())))).andExpect(status().isForbidden());
        mvc.perform(get("/api/menu").with(jwt().jwt(j -> j.subject(OWNER.toString()))))
                .andExpect(status().isBadRequest());
        jdbc.update("INSERT INTO sales_book.membership(user_id,shop_id) VALUES (?,?)", OWNER, OTHER_SHOP);
        mvc.perform(get("/api/menu").header("X-Shop-Id", OTHER_SHOP)
                .with(jwt().jwt(j -> j.subject(OWNER.toString())))).andExpect(status().isOk());
    }

    @Test
    void endpointContractsRemainStableAfterDomainReorganization() throws Exception {
        mvc.perform(get("/api/config")).andExpect(status().isOk())
                .andExpect(jsonPath("$.supabaseUrl").value("https://example.supabase.co"))
                .andExpect(jsonPath("$.supabasePublishableKey").value("sb_publishable_test_fixture"));
        mvc.perform(get("/api/account").with(owner())).andExpect(status().isOk())
                .andExpect(jsonPath("$.platformAdmin").value(false))
                .andExpect(jsonPath("$.shops[0].id").value(SHOP.toString()))
                .andExpect(jsonPath("$.shops[0].currency").value("MUR"))
                .andExpect(jsonPath("$.shops[0].timezone").value("+04:00"));
        mvc.perform(get("/api/shop").with(owner())).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(SHOP.toString()))
                .andExpect(jsonPath("$.name").value("Test coffee shop"));
        mvc.perform(post("/api/menu").with(owner()).contentType("application/json")
                .content("{\"name\":\"  \",\"price\":\"1.00\",\"active\":true,\"version\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.message").value("Check the required fields, quantities, and prices (up to two decimal places)."));
        mvc.perform(get("/api/admin/shops").with(owner())).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ADMIN_REQUIRED"))
                .andExpect(jsonPath("$.message").value("Platform administrator access required."));
    }

    @Test
    void auditFailureRollsBackShopCreation() throws Exception {
        jdbc.update("INSERT INTO sales_book.platform_admin(user_id) VALUES (?)", ADMIN);
        jdbc.execute("ALTER TABLE sales_book.admin_audit ADD CONSTRAINT reject_shop_creation CHECK (action <> 'SHOP_CREATED')");
        try {
            mvc.perform(post("/api/admin/shops").with(jwt().jwt(j -> j.subject(ADMIN.toString())))
                    .contentType("application/json").content("{\"name\":\"Must roll back\"}"))
                    .andExpect(status().isServiceUnavailable());
            assertThat(jdbc.queryForObject("SELECT count(*) FROM sales_book.shop WHERE name = 'Must roll back'", Integer.class))
                    .isZero();
            assertThat(jdbc.queryForObject("SELECT count(*) FROM sales_book.admin_audit", Integer.class)).isZero();
        } finally {
            jdbc.execute("ALTER TABLE sales_book.admin_audit DROP CONSTRAINT reject_shop_creation");
        }
    }

    @Test
    void removedMembershipCannotRaceAWaitingSale() throws Exception {
        String body = payload(UUID.randomUUID(), item("Coffee", "1.00"), 1);
        try (var connection = Objects.requireNonNull(jdbc.getDataSource()).getConnection();
             var executor = Executors.newSingleThreadExecutor()) {
            connection.setAutoCommit(false);
            try (var lock = connection.prepareStatement("SELECT id FROM sales_book.shop WHERE id = ? FOR UPDATE")) {
                lock.setObject(1, SHOP);
                lock.executeQuery().close();
            }
            Future<Integer> waiting = executor.submit(() -> mvc.perform(post("/api/sales").with(owner())
                    .contentType("application/json").content(body)).andReturn().getResponse().getStatus());
            Thread.sleep(250);
            assertThat(waiting.isDone()).isFalse();
            try (var removal = connection.prepareStatement("DELETE FROM sales_book.membership WHERE user_id = ? AND shop_id = ?")) {
                removal.setObject(1, OWNER);
                removal.setObject(2, SHOP);
                removal.executeUpdate();
            }
            connection.commit();
            assertThat(waiting.get(10, TimeUnit.SECONDS)).isEqualTo(403);
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM sales_book.sale", Integer.class)).isZero();
    }
}
