package com.slotly.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.slotly.business.BusinessRepository;
import com.slotly.business.HolidayRepository;
import com.slotly.business.ServiceOfferingRepository;
import com.slotly.business.WorkingHoursRepository;
import com.slotly.user.UserRepository;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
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
class BookingIntegrationTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private BookingRepository bookingRepository;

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

    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Autowired
    private Environment environment;

    private LocalDate futureMonday;

    @BeforeEach
    void setUp() {
        bookingRepository.deleteAll();
        holidayRepository.deleteAll();
        workingHoursRepository.deleteAll();
        serviceRepository.deleteAll();
        businessRepository.deleteAll();
        userRepository.deleteAll();

        futureMonday = LocalDate.now(ZoneOffset.UTC)
                .plusDays(14)
                .with(TemporalAdjusters.next(DayOfWeek.MONDAY));
    }

    @Test
    void bookingLifecycleSlotsRescheduleAndCompleteWorkEndToEnd() throws Exception {
        String ownerToken = registerAndGetToken("Owner", "owner@example.com", "OWNER");
        String customerToken = registerAndGetToken("Alice", "alice@example.com", "CUSTOMER");

        long businessId = createBusiness(ownerToken, "UTC");
        long serviceId = createService(ownerToken, "Consultation", 60);

        MvcResult slotsResult = mockMvc.perform(get("/api/businesses/{id}/slots", businessId)
                        .param("serviceId", String.valueOf(serviceId))
                        .param("date", futureMonday.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(8)))
                .andReturn();

        JsonNode slots = jsonMapper.readTree(slotsResult.getResponse().getContentAsString());
        String firstSlotStart = slots.get(0).get("startTime").asString();
        String secondSlotStart = slots.get(1).get("startTime").asString();

        MvcResult bookResult = mockMvc.perform(post("/api/bookings")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "businessId": %d,
                                  "serviceId": %d,
                                  "startTime": "%s",
                                  "notes": "First visit"
                                }
                                """.formatted(businessId, serviceId, firstSlotStart)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andReturn();

        long bookingId = jsonMapper.readTree(bookResult.getResponse().getContentAsString())
                .get("id").asLong();

        mockMvc.perform(get("/api/businesses/{id}/slots", businessId)
                        .param("serviceId", String.valueOf(serviceId))
                        .param("date", futureMonday.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(7)));

        mockMvc.perform(get("/api/bookings/my")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(bookingId));

        mockMvc.perform(patch("/api/bookings/{id}/reschedule", bookingId)
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "newStartTime": "%s" }
                                """.formatted(secondSlotStart)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startTime").value(secondSlotStart));

        mockMvc.perform(get("/api/owner/bookings")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].customerName").value("Alice"));

        mockMvc.perform(patch("/api/bookings/{id}/complete", bookingId)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/bookings/{id}/complete", bookingId)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        mockMvc.perform(patch("/api/bookings/{id}/cancel", bookingId)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isConflict());
    }

    @Test
    void javaMailSenderIsConfiguredForMailpit() {
        assertThat(environment.getProperty("spring.mail.host")).isEqualTo("localhost");
        assertThat(environment.getProperty("spring.mail.port")).isEqualTo("1025");
        assertThat(mailSender).isInstanceOf(JavaMailSenderImpl.class);
        JavaMailSenderImpl impl = (JavaMailSenderImpl) mailSender;
        assertThat(impl.getHost()).isEqualTo("localhost");
        assertThat(impl.getPort()).isEqualTo(1025);
    }

    @Test
    void cancelFreesSlotAndRealConflictCheckerBlocksHoursHolidaysAndDeactivatesService() throws Exception {
        String ownerToken = registerAndGetToken("Owner", "owner2@example.com", "OWNER");
        String customer1Token = registerAndGetToken("Alice", "alice2@example.com", "CUSTOMER");
        String customer2Token = registerAndGetToken("Bob", "bob2@example.com", "CUSTOMER");

        long businessId = createBusiness(ownerToken, "UTC");
        long serviceId = createService(ownerToken, "Deep Massage", 60);

        String slotStart = futureMonday + "T10:00:00Z";

        MvcResult created = mockMvc.perform(post("/api/bookings")
                        .header("Authorization", "Bearer " + customer1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "businessId": %d,
                                  "serviceId": %d,
                                  "startTime": "%s"
                                }
                                """.formatted(businessId, serviceId, slotStart)))
                .andExpect(status().isCreated())
                .andReturn();
        long bookingId = jsonMapper.readTree(created.getResponse().getContentAsString())
                .get("id").asLong();

        mockMvc.perform(post("/api/owner/business/holidays")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "holidayDate": "%s", "reason": "Blocked Day" }
                                """.formatted(futureMonday)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.affectedBookings", hasSize(1)))
                .andExpect(jsonPath("$.affectedBookings[0].bookingId").value(bookingId));

        mockMvc.perform(put("/api/owner/business/working-hours")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "days": [
                                    { "dayOfWeek": 1, "startTime": "12:00", "endTime": "17:00", "closed": false }
                                  ]
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.affectedBookings", hasSize(1)))
                .andExpect(jsonPath("$.affectedBookings[0].bookingId").value(bookingId));

        mockMvc.perform(delete("/api/owner/business/services/{id}", serviceId)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.action").value("DEACTIVATED"))
                .andExpect(jsonPath("$.service.active").value(false));

        long secondServiceId = createService(ownerToken, "Quick Trim", 30);

        mockMvc.perform(patch("/api/bookings/{id}/cancel", bookingId)
                        .header("Authorization", "Bearer " + customer2Token))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/bookings/{id}/cancel", bookingId)
                        .header("Authorization", "Bearer " + customer1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        mockMvc.perform(post("/api/bookings")
                        .header("Authorization", "Bearer " + customer2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "businessId": %d,
                                  "serviceId": %d,
                                  "startTime": "%s"
                                }
                                """.formatted(businessId, secondServiceId, slotStart)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    private String registerAndGetToken(String name, String email, String role) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "%s",
                                  "email": "%s",
                                  "password": "Password123!",
                                  "role": "%s",
                                  "timeZone": "UTC"
                                }
                                """.formatted(name, email, role)))
                .andExpect(status().isCreated())
                .andReturn();
        return jsonMapper.readTree(result.getResponse().getContentAsString()).get("token").asString();
    }

    private long createBusiness(String ownerToken, String timeZone) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/owner/business")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Test Biz",
                                  "category": "Salon",
                                  "city": "London",
                                  "timeZone": "%s"
                                }
                                """.formatted(timeZone)))
                .andExpect(status().isCreated())
                .andReturn();
        return jsonMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private long createService(String ownerToken, String name, int durationMinutes) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/owner/business/services")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "%s",
                                  "durationMinutes": %d,
                                  "price": 50.00
                                }
                                """.formatted(name, durationMinutes)))
                .andExpect(status().isCreated())
                .andReturn();
        return jsonMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }
}
