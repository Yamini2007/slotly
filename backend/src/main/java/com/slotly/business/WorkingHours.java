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
import java.time.LocalTime;

/**
 * Weekly schedule rule for one day of the week (1 = Monday .. 7 = Sunday)
 * expressed in the business's local time zone.
 */
@Entity
@Table(name = "working_hours")
public class WorkingHours {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "business_id", nullable = false)
    private Business business;

    @Column(name = "day_of_week", nullable = false)
    private short dayOfWeek;

    @Column(name = "start_time")
    private LocalTime startTime;

    @Column(name = "end_time")
    private LocalTime endTime;

    @Column(nullable = false)
    private boolean closed;

    protected WorkingHours() {
    }

    public WorkingHours(
            Business business,
            short dayOfWeek,
            LocalTime startTime,
            LocalTime endTime,
            boolean closed) {
        this.business = business;
        this.dayOfWeek = dayOfWeek;
        this.startTime = closed ? null : startTime;
        this.endTime = closed ? null : endTime;
        this.closed = closed;
    }

    public Long getId() {
        return id;
    }

    public Business getBusiness() {
        return business;
    }

    public short getDayOfWeek() {
        return dayOfWeek;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public boolean isClosed() {
        return closed;
    }

    public void update(LocalTime startTime, LocalTime endTime, boolean closed) {
        this.closed = closed;
        this.startTime = closed ? null : startTime;
        this.endTime = closed ? null : endTime;
    }
}
