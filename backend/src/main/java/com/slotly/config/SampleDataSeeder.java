package com.slotly.config;

import com.slotly.business.Business;
import com.slotly.business.BusinessRepository;
import com.slotly.business.BusinessService;
import com.slotly.business.HolidayRepository;
import com.slotly.business.ScheduleService;
import com.slotly.business.ServiceCatalogService;
import com.slotly.business.ServiceOfferingRepository;
import com.slotly.business.dto.BusinessRequest;
import com.slotly.business.dto.HolidayRequest;
import com.slotly.business.dto.ServiceRequest;
import com.slotly.business.dto.WorkingHoursItemRequest;
import com.slotly.business.dto.WorkingHoursUpdateRequest;
import com.slotly.user.Role;
import com.slotly.user.User;
import com.slotly.user.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("dev")
public class SampleDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SampleDataSeeder.class);

    private final UserRepository userRepository;
    private final BusinessRepository businessRepository;
    private final ServiceOfferingRepository serviceRepository;
    private final HolidayRepository holidayRepository;
    private final BusinessService businessService;
    private final ServiceCatalogService serviceCatalogService;
    private final ScheduleService scheduleService;
    private final PasswordEncoder passwordEncoder;
    private final String ownerPassword;
    private final String customerPassword;

    public SampleDataSeeder(
            UserRepository userRepository,
            BusinessRepository businessRepository,
            ServiceOfferingRepository serviceRepository,
            HolidayRepository holidayRepository,
            BusinessService businessService,
            ServiceCatalogService serviceCatalogService,
            ScheduleService scheduleService,
            PasswordEncoder passwordEncoder,
            @Value("${SEED_OWNER_PASSWORD:}") String ownerPassword,
            @Value("${SEED_CUSTOMER_PASSWORD:}") String customerPassword) {
        this.userRepository = userRepository;
        this.businessRepository = businessRepository;
        this.serviceRepository = serviceRepository;
        this.holidayRepository = holidayRepository;
        this.businessService = businessService;
        this.serviceCatalogService = serviceCatalogService;
        this.scheduleService = scheduleService;
        this.passwordEncoder = passwordEncoder;
        this.ownerPassword = ownerPassword;
        this.customerPassword = customerPassword;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (ownerPassword == null || ownerPassword.isBlank()
                || customerPassword == null || customerPassword.isBlank()) {
            log.warn("Skipping sample data seeding: SEED_OWNER_PASSWORD or SEED_CUSTOMER_PASSWORD is not set");
            return;
        }

        ensureUser("Maya Customer", "customer@slotly.dev", customerPassword, Role.CUSTOMER, "Asia/Kolkata");

        User salonOwner = ensureUser("Elena Studio", "owner.salon@slotly.dev", ownerPassword, Role.OWNER, "Asia/Kolkata");
        seedSalonBusiness(salonOwner);

        User clinicOwner = ensureUser("Dr. Arjun Care", "owner.clinic@slotly.dev", ownerPassword, Role.OWNER, "America/New_York");
        seedClinicBusiness(clinicOwner);
    }

    private User ensureUser(String name, String email, String rawPassword, Role role, String timeZone) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseGet(() -> userRepository.save(
                        new User(name, email, passwordEncoder.encode(rawPassword), role, timeZone)));
    }

    private void seedSalonBusiness(User owner) {
        Business business = businessRepository.findByOwnerId(owner.getId()).orElse(null);
        if (business == null) {
            businessService.createBusiness(owner.getId(), new BusinessRequest(
                    "Lumina Hair & Spa",
                    "Salon",
                    "Modern hair styling, grooming, and relaxing spa treatments.",
                    "Bengaluru",
                    "42 Indiranagar 100 Feet Rd",
                    "Asia/Kolkata"
            ));
            business = businessRepository.findByOwnerId(owner.getId()).orElseThrow();
            scheduleService.updateWorkingHours(owner.getId(), new WorkingHoursUpdateRequest(List.of(
                    new WorkingHoursItemRequest((short) 6, LocalTime.of(10, 0), LocalTime.of(16, 0), false)
            )));
        }

        if (serviceRepository.findByBusinessIdOrderByIdAsc(business.getId()).isEmpty()) {
            serviceCatalogService.createService(owner.getId(), new ServiceRequest(
                    "Signature Haircut", "Consultation, wash, cut, and blow-dry", 45, new BigDecimal("600.00"), true));
            serviceCatalogService.createService(owner.getId(), new ServiceRequest(
                    "Aromatherapy Massage", "Full-body relaxation session", 60, new BigDecimal("1400.00"), true));
        }

        LocalDate sampleHoliday = LocalDate.of(2027, 1, 26);
        if (!holidayRepository.existsByBusinessIdAndHolidayDate(business.getId(), sampleHoliday)) {
            scheduleService.addHoliday(owner.getId(), new HolidayRequest(sampleHoliday, "Republic Day"));
        }
    }

    private void seedClinicBusiness(User owner) {
        Business business = businessRepository.findByOwnerId(owner.getId()).orElse(null);
        if (business == null) {
            businessService.createBusiness(owner.getId(), new BusinessRequest(
                    "Harbor Dental & Wellness",
                    "Healthcare",
                    "Preventive dental checkups, cleanings, and consultations.",
                    "New York",
                    "250 West 57th St",
                    "America/New_York"
            ));
            business = businessRepository.findByOwnerId(owner.getId()).orElseThrow();
        }

        if (serviceRepository.findByBusinessIdOrderByIdAsc(business.getId()).isEmpty()) {
            serviceCatalogService.createService(owner.getId(), new ServiceRequest(
                    "Dental Checkup", "Comprehensive oral exam and consultation", 30, new BigDecimal("95.00"), true));
            serviceCatalogService.createService(owner.getId(), new ServiceRequest(
                    "Teeth Cleaning", "Routine dental hygiene cleaning", 45, new BigDecimal("130.00"), true));
        }
    }
}
