package com.slotly.business;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.slotly.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@Testcontainers
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BusinessIntegrationTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private HolidayRepository holidayRepository;

    @Autowired
    private WorkingHoursRepository workingHoursRepository;

    @Autowired
    private ServiceOfferingRepository serviceRepository;

    @Autowired
    private BusinessRepository businessRepository;

    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void cleanDatabase() {
        holidayRepository.deleteAll();
        workingHoursRepository.deleteAll();
        serviceRepository.deleteAll();
        businessRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void ownerCanCreateViewUpdateBusinessAndPublicCanSearch() throws Exception {
        String ownerToken = registerAndGetToken("Owner One", "owner1@example.com", "OWNER");

        String createBody = """
                {
                  "name": "Zen Studio",
                  "category": "Wellness",
                  "description": "Calm yoga and massage",
                  "city": "Bengaluru",
                  "address": "10 MG Road",
                  "timeZone": "Asia/Kolkata"
                }
                """;

        MvcResult createResult = mockMvc.perform(post("/api/owner/business")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Zen Studio"))
                .andExpect(jsonPath("$.city").value("Bengaluru"))
                .andExpect(jsonPath("$.timeZone").value("Asia/Kolkata"))
                .andReturn();

        long businessId = jsonMapper.readTree(createResult.getResponse().getContentAsString())
                .get("id").asLong();

        mockMvc.perform(post("/api/owner/business")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/owner/business")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(businessId));

        String updateBody = """
                {
                  "name": "Zen Wellness Studio",
                  "category": "Wellness",
                  "description": "Updated description",
                  "city": "Bengaluru",
                  "address": "20 Indiranagar",
                  "timeZone": "Asia/Kolkata"
                }
                """;

        mockMvc.perform(put("/api/owner/business")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Zen Wellness Studio"))
                .andExpect(jsonPath("$.address").value("20 Indiranagar"));

        mockMvc.perform(get("/api/owner/business/working-hours")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(7)));

        mockMvc.perform(get("/api/businesses")
                        .param("q", "wellness")
                        .param("city", "bengaluru"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(businessId));

        mockMvc.perform(get("/api/businesses/{id}", businessId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.business.name").value("Zen Wellness Studio"))
                .andExpect(jsonPath("$.workingHours", hasSize(7)));
    }

    @Test
    void ownerCanManageServicesWorkingHoursAndHolidays() throws Exception {
        String ownerToken = registerAndGetToken("Owner Two", "owner2@example.com", "OWNER");
        long businessId = createBusiness(ownerToken, "Sharp Cuts", "Salon", "Austin");

        String createServiceBody = """
                {
                  "name": "Classic Haircut",
                  "description": "Wash and cut",
                  "durationMinutes": 30,
                  "price": 35.00
                }
                """;

        MvcResult serviceResult = mockMvc.perform(post("/api/owner/business/services")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createServiceBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Classic Haircut"))
                .andExpect(jsonPath("$.active").value(true))
                .andReturn();

        long serviceId = jsonMapper.readTree(serviceResult.getResponse().getContentAsString())
                .get("id").asLong();

        String updateServiceBody = """
                {
                  "name": "Deluxe Haircut",
                  "description": "Cut and styling",
                  "durationMinutes": 45,
                  "price": 50.00,
                  "active": true
                }
                """;

        mockMvc.perform(put("/api/owner/business/services/{id}", serviceId)
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateServiceBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Deluxe Haircut"))
                .andExpect(jsonPath("$.durationMinutes").value(45));

        String hoursUpdateBody = """
                {
                  "days": [
                    { "dayOfWeek": 1, "startTime": "10:00", "endTime": "19:00", "closed": false },
                    { "dayOfWeek": 6, "startTime": "10:00", "endTime": "14:00", "closed": false }
                  ]
                }
                """;

        mockMvc.perform(put("/api/owner/business/working-hours")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(hoursUpdateBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].startTime").value("10:00:00"))
                .andExpect(jsonPath("$[5].closed").value(false));

        String holidayBody = """
                {
                  "holidayDate": "2027-01-01",
                  "reason": "New Year's Day"
                }
                """;

        MvcResult holidayResult = mockMvc.perform(post("/api/owner/business/holidays")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(holidayBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.holidayDate").value("2027-01-01"))
                .andReturn();

        long holidayId = jsonMapper.readTree(holidayResult.getResponse().getContentAsString())
                .get("id").asLong();

        mockMvc.perform(get("/api/owner/business/holidays")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].reason").value("New Year's Day"));

        mockMvc.perform(get("/api/businesses/{id}", businessId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.services", hasSize(1)))
                .andExpect(jsonPath("$.holidays", hasSize(1)));

        mockMvc.perform(delete("/api/owner/business/holidays/{id}", holidayId)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/owner/business/holidays")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(delete("/api/owner/business/services/{id}", serviceId)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.action").value("DELETED"));
    }

    @Test
    void customersAndUnauthenticatedRequestsAreBlockedFromOwnerEndpoints() throws Exception {
        mockMvc.perform(get("/api/owner/business"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/owner/business/holidays")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "holidayDate": "2027-01-01", "reason": "Holiday" }
                                """))
                .andExpect(status().isUnauthorized());

        String customerToken = registerAndGetToken("Alice Customer", "customer@example.com", "CUSTOMER");

        mockMvc.perform(get("/api/owner/business")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/owner/business")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Not Allowed",
                                  "category": "Salon",
                                  "city": "Austin",
                                  "timeZone": "America/Chicago"
                                }
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/owner/business/services")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Cut", "durationMinutes": 30, "price": 20.00 }
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/owner/business/working-hours")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "days": [ { "dayOfWeek": 1, "startTime": "09:00", "endTime": "17:00", "closed": false } ] }
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/owner/business/holidays")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "holidayDate": "2027-01-01", "reason": "Holiday" }
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void otherOwnersCannotModifyOrDeleteAnotherOwnersServicesOrHolidays() throws Exception {
        String owner1Token = registerAndGetToken("Owner One", "ownerA@example.com", "OWNER");
        String owner2Token = registerAndGetToken("Owner Two", "ownerB@example.com", "OWNER");

        createBusiness(owner1Token, "Owner One Biz", "Salon", "Austin");
        createBusiness(owner2Token, "Owner Two Biz", "Clinic", "Dallas");

        MvcResult serviceResult = mockMvc.perform(post("/api/owner/business/services")
                        .header("Authorization", "Bearer " + owner1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Private Service", "durationMinutes": 30, "price": 40.00 }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long serviceId = jsonMapper.readTree(serviceResult.getResponse().getContentAsString())
                .get("id").asLong();

        MvcResult holidayResult = mockMvc.perform(post("/api/owner/business/holidays")
                        .header("Authorization", "Bearer " + owner1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "holidayDate": "2027-02-01", "reason": "Closed" }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long holidayId = jsonMapper.readTree(holidayResult.getResponse().getContentAsString())
                .get("id").asLong();

        mockMvc.perform(put("/api/owner/business/services/{id}", serviceId)
                        .header("Authorization", "Bearer " + owner2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Hijacked", "durationMinutes": 30, "price": 1.00 }
                                """))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/owner/business/services/{id}", serviceId)
                        .header("Authorization", "Bearer " + owner2Token))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/owner/business/holidays/{id}", holidayId)
                        .header("Authorization", "Bearer " + owner2Token))
                .andExpect(status().isNotFound());
    }

    private String registerAndGetToken(String name, String email, String role) throws Exception {
        String body = """
                {
                  "name": "%s",
                  "email": "%s",
                  "password": "Password123!",
                  "role": "%s",
                  "timeZone": "UTC"
                }
                """.formatted(name, email, role);

        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode json = jsonMapper.readTree(result.getResponse().getContentAsString());
        return json.get("token").asString();
    }

    private long createBusiness(String token, String name, String category, String city) throws Exception {
        String body = """
                {
                  "name": "%s",
                  "category": "%s",
                  "description": "Test business",
                  "city": "%s",
                  "address": "1 Main St",
                  "timeZone": "America/Chicago"
                }
                """.formatted(name, category, city);

        MvcResult result = mockMvc.perform(post("/api/owner/business")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();

        return jsonMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }
}
