package com.revibe.backend.infrastructure.adapters.input.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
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
        UUID minor = data.user(LocalDate.now().minusYears(17).toString());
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

    /** En medio del Pacífico, donde no hay planes de otros. */
    private static final String AREA = "events?lat=-40&lon=-120&radiusKm=50";

    @Test
    void recommendsPlansByFriendsTasteAndDistance() throws Exception {
        UUID host = data.user();
        UUID friend = data.user();
        data.befriend(me, friend);
        data.category(data.event(host, "private", "-3 days", me), "techno");
        UUID far = nearby(data.event(host, "public", "1 day"), -40.3);
        UUID near = nearby(data.event(host, "public", "1 day"), -40.01);
        UUID techno = nearby(data.event(host, "public", "1 day"), -40.3);
        data.category(techno, "techno");
        UUID withFriend = nearby(data.event(host, "public", "1 day", friend), -40.3);
        UUID ofFriend = nearby(data.event(friend, "friends", "20 days"), -40.4);
        nearby(data.event(host, "public", "1 day"), -41); // a más de 100 km

        String json = discover(me, AREA);

        assertThat(strings(json, "$[*].event.id")).containsExactly(withFriend.toString(), ofFriend.toString(),
                techno.toString(), near.toString(), far.toString());
        assertThat(JsonPath.<Integer>read(json, "$[0].friendsGoingCount")).isEqualTo(1);
        assertThat(strings(json, "$[0].friendsGoing[*].id")).containsExactly(friend.toString());
        assertThat(JsonPath.<Integer>read(json, "$[0].participantCount")).isEqualTo(2);
        assertThat(JsonPath.<Double>read(json, "$[3].distanceKm")).isEqualTo(1.1);

        assertThat(strings(discover(me, "events"), "$[*].event.id")).contains(withFriend.toString());
    }

    @Test
    void neverRecommendsPlansYouCannotJoin() throws Exception {
        UUID host = data.user();
        UUID blocked = data.user();
        data.block(blocked, me);
        UUID suspended = data.user();
        data.suspend(suspended);
        nearby(data.event(me, "public", "1 day"), -40);
        nearby(data.event(host, "public", "1 day", me), -40);
        nearby(data.event(host, "private", "1 day"), -40);
        nearby(data.event(host, "friends", "1 day"), -40);
        nearby(data.event(host, "public", "-10 minutes"), -40);
        nearby(data.event(blocked, "public", "1 day"), -40);
        nearby(data.event(suspended, "public", "1 day"), -40);
        data.cancel(nearby(data.event(host, "public", "1 day"), -40));
        for (String status : List.of("invited", "declined", "left", "removed")) {
            data.participant(nearby(data.event(host, "public", "1 day"), -40), me, "member", status);
        }
        UUID full = nearby(data.event(host, "public", "1 day", data.user()), -40);
        jdbc.update("UPDATE event SET max_participants = 2 WHERE id = ?", full);

        assertThat(strings(discover(me, AREA), "$[*].event.id")).isEmpty();
    }

    @Test
    void friendsPlansOfThisWeekByDate() throws Exception {
        UUID friend = data.user();
        data.befriend(me, friend);
        UUID host = data.user();
        UUID onlyFollowed = data.user();
        data.follow(me, onlyFollowed);
        UUID later = data.event(host, "public", "6 days", friend);
        UUID sooner = data.event(friend, "friends", "2 hours");
        data.event(host, "public", "1 day"); // no va nadie
        data.event(onlyFollowed, "public", "1 day"); // le sigo, pero no es amigo
        data.event(friend, "public", "8 days");
        data.event(friend, "public", "-10 minutes"); // ya ha empezado
        data.event(friend, "private", "1 day");
        data.event(host, "friends", "1 day", friend); // solo amigos del organizador
        data.event(friend, "public", "1 day", me);
        UUID blocked = data.user();
        data.block(me, blocked);
        data.event(blocked, "public", "1 day", friend);

        String json = discover(me, "friends-plans");

        assertThat(strings(json, "$[*].event.id")).containsExactly(sooner.toString(), later.toString());
        assertThat(strings(json, "$[*].friendsGoing[*].id")).containsExactly(friend.toString(), friend.toString());
    }

    @Test
    void exploresPostsOfPublicAccountsYouDoNotFollow() throws Exception {
        UUID friend = data.user();
        data.follow(me, friend);
        UUID stranger = data.user();
        UUID close = data.user();
        data.follow(friend, close);
        UUID other = data.user();
        UUID plain = data.post(stranger, "1 hour");
        UUID old = data.post(stranger, "20 days");
        UUID ofClose = data.post(close, "1 hour");
        UUID liked = data.post(stranger, "1 hour");
        data.like(liked, friend, other);
        UUID discussed = data.post(stranger, "1 hour");
        data.comment(discussed, friend);
        data.comment(discussed, other);
        data.comment(discussed, other); // la misma persona cuenta una vez
        UUID selfLiked = data.post(stranger, "2 days");
        data.like(selfLiked, stranger);

        UUID hidden = data.user();
        data.makePrivate(hidden);
        UUID blocked = data.user();
        data.block(blocked, me);
        UUID suspended = data.user();
        data.suspend(suspended);
        UUID noPhotos = data.post(stranger, "1 hour");
        jdbc.update("UPDATE photo SET status = 'deleted' WHERE id = (SELECT cover_photo_id FROM post WHERE id = ?)",
                noPhotos);
        List<String> never = List.of(data.post(me, "1 hour").toString(), data.post(friend, "1 hour").toString(),
                data.post(hidden, "1 hour").toString(), data.post(blocked, "1 hour").toString(),
                data.post(suspended, "1 hour").toString(), data.post(stranger, "31 days").toString(),
                noPhotos.toString());

        String json = discover(me, "posts");

        List<String> mine = List.of(discussed.toString(), liked.toString(), ofClose.toString(), plain.toString(),
                selfLiked.toString(), old.toString());
        assertThat(strings(json, "$.posts[*].id")).doesNotContainAnyElementsOf(never);
        assertThat(strings(json, "$.posts[*].id").stream().filter(mine::contains)).containsExactlyElementsOf(mine);
        assertThat(JsonPath.<List<Integer>>read(json, "$.posts[?(@.id == '" + liked + "')].likeCount"))
                .containsExactly(2);
        assertThat(JsonPath.<List<Object>>read(json, "$.posts[?(@.id == '" + liked + "')].cover.url")).hasSize(1)
                .doesNotContainNull();
    }

    @Test
    void explorePagesByOffset() throws Exception {
        UUID stranger = data.user();
        data.post(stranger, "1 hour");
        data.post(stranger, "1 hour");

        String first = getJson("posts?limit=1");
        String second = getJson("posts?limit=1&offset=1");

        assertThat(JsonPath.<Integer>read(first, "$.nextOffset")).isEqualTo(1);
        assertThat(strings(second, "$.posts[*].id")).hasSize(1).isNotEqualTo(strings(first, "$.posts[*].id"));
        assertThat(JsonPath.<Object>read(getJson("posts?offset=1000"), "$.nextOffset")).isNull();
    }

    @Test
    void dismissedPeopleAreNotSuggestedUntilRestored() throws Exception {
        UUID follower = data.user();
        data.follow(follower, me);
        UUID popular = data.user();
        data.follow(data.user(), popular);
        String path = "/api/v1/discover/users/{id}/dismiss";
        assertThat(strings(discover(me, "users"), "$[*].user.id")).contains(follower.toString(), popular.toString());

        call(post(path, follower), 204);
        call(post(path, follower), 204); // repetirlo no hace nada
        call(post(path, popular), 204);

        assertThat(strings(discover(me, "users"), "$[*].user.id")).doesNotContain(follower.toString(),
                popular.toString());
        // Solo para quien lo descarta
        UUID other = data.user();
        data.follow(follower, other);
        assertThat(strings(discover(other, "users"), "$[*].user.id")).contains(follower.toString());

        call(delete(path, follower), 204);
        call(delete(path, follower), 204);
        assertThat(strings(discover(me, "users"), "$[*].user.id")).contains(follower.toString())
                .doesNotContain(popular.toString());

        UUID blocked = data.user();
        data.block(blocked, me);
        call(post(path, blocked), 404);
        call(post(path, UUID.randomUUID()), 404);
    }

    @Test
    void dismissedPlansAreNotRecommendedUntilRestored() throws Exception {
        UUID friend = data.user();
        data.befriend(me, friend);
        UUID plan = nearby(data.event(friend, "public", "1 day"), -40);
        String path = "/api/v1/discover/events/{id}/dismiss";
        assertThat(strings(discover(me, AREA), "$[*].event.id")).containsExactly(plan.toString());

        call(post(path, plan), 204);
        call(post(path, plan), 204);

        assertThat(strings(discover(me, AREA), "$[*].event.id")).isEmpty();
        assertThat(strings(discover(me, "friends-plans"), "$[*].event.id")).isEmpty();

        call(delete(path, plan), 204);
        assertThat(strings(discover(me, AREA), "$[*].event.id")).containsExactly(plan.toString());
        assertThat(strings(discover(me, "friends-plans"), "$[*].event.id")).containsExactly(plan.toString());

        call(post(path, data.event(data.user(), "private", "1 day")), 404);
        call(post(path, UUID.randomUUID()), 404);
    }

    private void call(MockHttpServletRequestBuilder request, int expectedStatus) throws Exception {
        mvc.perform(request.header(HttpHeaders.AUTHORIZATION, bearer(me))).andExpect(status().is(expectedStatus));
    }

    @Test
    void rejectsAWrongArea() throws Exception {
        for (String query : List.of("lat=40", "lon=3", "lat=91&lon=0", "lat=0&lon=181", "lat=NaN&lon=0",
                "lat=0&lon=0&radiusKm=0", "lat=0&lon=0&radiusKm=501")) {
            mvc.perform(get("/api/v1/discover/events?" + query).header(HttpHeaders.AUTHORIZATION, bearer(me)))
                    .andExpect(status().isBadRequest());
        }
    }

    private UUID nearby(UUID event, double lat) {
        data.at(event, lat, -120);
        return event;
    }

    private String discover(UUID viewer, String path) throws Exception {
        return getJson(viewer, path + (path.contains("?") ? "&" : "?") + "limit=50");
    }

    private String getJson(String path) throws Exception {
        return getJson(me, path);
    }

    private String getJson(UUID viewer, String path) throws Exception {
        return mvc.perform(get("/api/v1/discover/" + path).header(HttpHeaders.AUTHORIZATION, bearer(viewer)))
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
