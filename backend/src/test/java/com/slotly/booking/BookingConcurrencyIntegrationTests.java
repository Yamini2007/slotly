package com.slotly.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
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
class BookingConcurrencyIntegrationTests {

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

    @BeforeEach
    void cleanDatabase() {
        bookingRepository.deleteAll();
        holidayRepository.deleteAll();
        workingHoursRepository.deleteAll();
        serviceRepository.deleteAll();
        businessRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void fiftyConcurrentBookingRequestsAllowOnlyOneSuccessAndRejectFortyNineWithConflict() throws Exception {
        String ownerToken = registerAndGetToken("Owner", "owner.concurrent@example.com", "OWNER");
        String customerToken = registerAndGetToken("Customer", "cust.concurrent@example.com", "CUSTOMER");

        long businessId = createBusiness(ownerToken);
        long serviceId = createService(ownerToken);

        LocalDate futureMonday = LocalDate.now(ZoneOffset.UTC)
                .plusDays(14)
                .with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        String slotStart = futureMonday + "T10:00:00Z";

        String bookingPayload = """
                {
                  "businessId": %d,
                  "serviceId": %d,
                  "startTime": "%s"
                }
                """.formatted(businessId, serviceId, slotStart);

        int threadCount = 50;
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        AtomicInteger createdCount = new AtomicInteger();
        AtomicInteger conflictCount = new AtomicInteger();
        AtomicInteger unexpectedCount = new AtomicInteger();

        ExecutorService pool = Executors.newFixedThreadPool(threadCount);
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < threadCount; i++) {
            futures.add(pool.submit(() -> {
                readyLatch.countDown();
                try {
                    startLatch.await(15, TimeUnit.SECONDS);
                    int statusCode = mockMvc.perform(post("/api/bookings")
                                    .header("Authorization", "Bearer " + customerToken)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(bookingPayload))
                            .andReturn()
                            .getResponse()
                            .getStatus();

                    if (statusCode == 201) {
                        createdCount.incrementAndGet();
                    } else if (statusCode == 409) {
                        conflictCount.incrementAndGet();
                    } else {
                        unexpectedCount.incrementAndGet();
                    }
                } catch (Exception ex) {
                    unexpectedCount.incrementAndGet();
                }
            }));
        }

        assertThat(readyLatch.await(15, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();

        for (Future<?> future : futures) {
            future.get(30, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertThat(createdCount.get()).isEqualTo(1);
        assertThat(conflictCount.get()).isEqualTo(49);
        assertThat(unexpectedCount.get()).isZero();
        assertThat(bookingRepository.count()).isEqualTo(1L);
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
        JsonNode json = jsonMapper.readTree(result.getResponse().getContentAsString());
        return json.get("token").asString();
    }

    private long createBusiness(String ownerToken) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/owner/business")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Concurrent Studio",
                                  "category": "Salon",
                                  "city": "Austin",
                                  "timeZone": "UTC"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        return jsonMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private long createService(String ownerToken) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/owner/business/services")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Rapid Cut",
                                  "durationMinutes": 30,
                                  "price": 25.00
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        return jsonMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }
}
