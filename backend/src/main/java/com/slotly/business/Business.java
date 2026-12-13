package com.slotly.business;

import com.slotly.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Business profile managed by an OWNER user.
 * Stores its IANA time zone (e.g. "Asia/Kolkata") so working hours and slots
 * are always interpreted accurately regardless of server or customer time zones.
 */
@Entity
@Table(name = "businesses")
public class Business {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false, unique = true)
    private User owner;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 60)
    private String category;

    @Column(length = 1000)
    private String description;

    @Column(nullable = false, length = 80)
    private String city;

    @Column(length = 200)
    private String address;

    @Column(name = "time_zone", nullable = false, length = 64)
    private String timeZone;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Business() {
    }

    public Business(
            User owner,
            String name,
            String category,
            String description,
            String city,
            String address,
            String timeZone) {
        this.owner = owner;
        this.name = name;
        this.category = category;
        this.description = description;
        this.city = city;
        this.address = address;
        this.timeZone = timeZone;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public User getOwner() {
        return owner;
    }

    public String getName() {
        return name;
    }

    public String getCategory() {
        return category;
    }

    public String getDescription() {
        return description;
    }

    public String getCity() {
        return city;
    }

    public String getAddress() {
        return address;
    }

    public String getTimeZone() {
        return timeZone;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void updateProfile(
            String name,
            String category,
            String description,
            String city,
            String address,
            String timeZone) {
        this.name = name;
        this.category = category;
        this.description = description;
        this.city = city;
        this.address = address;
        this.timeZone = timeZone;
    }
}
