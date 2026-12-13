package com.slotly.business;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;

/**
 * Specific calendar date (in the business's local time zone) when the business is closed.
 */
@Entity
@Table(name = "holidays")
public class Holiday {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "business_id", nullable = false)
    private Business business;

    @Column(name = "holiday_date", nullable = false)
    private LocalDate holidayDate;

    @Column(length = 200)
    private String reason;

    protected Holiday() {
    }

    public Holiday(Business business, LocalDate holidayDate, String reason) {
        this.business = business;
        this.holidayDate = holidayDate;
        this.reason = reason;
    }

    public Long getId() {
        return id;
    }

    public Business getBusiness() {
        return business;
    }

    public LocalDate getHolidayDate() {
        return holidayDate;
    }

    public String getReason() {
        return reason;
    }
}
