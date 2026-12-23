package com.revibe.backend.infrastructure.adapters.input.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.revibe.backend.application.ports.output.security.SessionPort;
import com.revibe.backend.support.DiscoveryData;
import com.revibe.backend.support.IntegrationTest;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * /discover por HTTP contra PostgreSQL y Neo4j reales. En ellos hay más gente: solo se mira a los usuarios de cada
 * test.
 */
class DiscoveryIntegrationTest extends IntegrationTest {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private SessionPort sessions;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private Neo4jClient neo4j;

    private MockMvc mvc;
    private DiscoveryData data;
    private UUID me;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        data = new DiscoveryData(jdbc, neo4j);
        me = data.user();
    }

    @AfterEach
    void cleanUp() {
        data.cleanUp();
    }

    @Test
    void suggestsPeopleWithSomethingInCommonBestFirst() throws Exception {
        UUID friend = data.user();
        UUID follower = data.user();
        UUID mate = data.user();
        UUID mutual = data.user();
        UUID fromCancelledPlan = data.user();
        data.befriend(me, friend);
        data.follow(friend, mutual);
        data.follow(follower, me);
        data.event(mate, "private", "-2 days", me);
        data.event(me, "private", "-1 day", mate);
        data.cancel(data.event(fromCancelledPlan, "private", "-1 day", me));
        data.event(fromCancelledPlan, "private", "2 days", me); // aún no han coincidido

        String json = discover(me, "users");

        assertThat(strings(json, "$[*].user.id")).startsWith(follower.toString(), mate.toString(), mutual.toString())
                .doesNotContain(me.toString(), friend.toString(), fromCancelledPlan.toString());
        assertThat(strings(json, "$[*].reason")).startsWith("follows_you", "shared_plans", "mutual_follows");
        assertThat(JsonPath.<Integer>read(json, "$[1].sharedPlanCount")).isEqualTo(2);
        assertThat(JsonPath.<String>read(json, "$[1].sharedPlanTitle")).isEqualTo("Cena");
        assertThat(JsonPath.<Integer>read(json, "$[2].mutualCount")).isEqualTo(1);
        assertThat(strings(json, "$[2].mutualUsers[*].id")).containsExactly(friend.toString());
    }

    @Test
    void neverSuggestsWhoItShouldNot() throws Exception {
        UUID friend = data.user();
        data.follow(me, friend);
        UUID blockedByMe = data.user();
        UUID blockedMe = data.user();
        UUID suspended = data.user();
        UUID minor = data.user(LocalDate.now().minusYears(15).toString());
        UUID requested = data.user();
        UUID fine = data.user();
        for (UUID id : List.of(blockedByMe, blockedMe, suspended, minor, requested, fine)) {
            data.follow(friend, id);
        }
        // Solo en PostgreSQL: el grafo aún no se ha enterado
        jdbc.update("INSERT INTO user_block (blocker_id, blocked_id) VALUES (?, ?)", me, blockedByMe);
        data.block(blockedMe, me);
        data.suspend(suspended);
        data.makePrivate(requested);
        data.follow(minor, friend);
        mvc.perform(post("/api/v1/users/{id}/follow", requested).header(HttpHeaders.AUTHORIZATION, bearer(me)))
                .andExpect(status().isOk());

        assertThat(strings(discover(me, "users"), "$[*].user.id")).contains(fine.toString())
                .doesNotContain(blockedByMe.toString(), blockedMe.toString(), suspended.toString(), minor.toString(),
                        requested.toString());
        // Y al revés: a un menor no se le sugieren adultos
        assertThat(strings(discover(minor, "users"), "$[*].user.id")).doesNotContain(fine.toString(), me.toString());
    }

    @Test
    void whoIsNotInTheGraphYetGetsPopularPublicAccounts() throws Exception {
        UUID popular = data.user();
        UUID hidden = data.user();
        data.makePrivate(hidden);
        for (int i = 0; i < 5; i++) {
            UUID fan = data.user();
            data.follow(fan, popular);
            data.follow(fan, hidden);
        }
        neo4j.query("MATCH (u:User {id: $id}) DETACH DELETE u").bind(me.toString()).to("id").run();

        String json = discover(me, "users");

        assertThat(strings(json, "$[?(@.user.id == '" + popular + "')].reason")).containsExactly("popular");
        assertThat(strings(json, "$[*].user.id")).doesNotContain(hidden.toString());
        mvc.perform(get("/api/v1/discover/users")).andExpect(status().isUnauthorized());
    }

    private String discover(UUID viewer, String path) throws Exception {
        return mvc.perform(get("/api/v1/discover/" + path).queryParam("limit", "50")
                .header(HttpHeaders.AUTHORIZATION, bearer(viewer)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
    }

    private String bearer(UUID user) {
        return "Bearer " + sessions.create(user);
    }

    private static List<String> strings(String json, String path) {
        return JsonPath.read(json, path);
    }
}
