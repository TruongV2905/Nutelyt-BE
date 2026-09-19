package com.nqt.nutelyt_be.entity;

import com.nqt.nutelyt_be.constant.ActivityLevel;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Builder
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class HealthProfile {

    @Id
    @GeneratedValue
    @UuidGenerator
    UUID id;


    Double heightCm;
    Double weightKg;

    Double bmr;

    Double bmi;

    @CreationTimestamp
    @Column(updatable = false)
    LocalDateTime createdAt;

    @UpdateTimestamp
    LocalDateTime updatedAt;

    @Enumerated(EnumType.STRING)
    ActivityLevel activityLevel;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "diet_id")
    Diet diet;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "health_goal_id", nullable = false)
    HealthGoal healthGoal;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "health_profile_medical_conditions",
            joinColumns = @JoinColumn(name = "health_profile_id"),
            inverseJoinColumns = @JoinColumn(name = "medical_condition_id")
    )
    @Builder.Default
    Set<MedicalCondition> medicalConditions = new LinkedHashSet<>();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "health_profile_allergies",
            joinColumns = @JoinColumn(name = "health_profile_id"),
            inverseJoinColumns = @JoinColumn(name = "allergy_id")
    )
    @Builder.Default
    Set<Allergy> allergies = new LinkedHashSet<>();

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "health_profile_custom_allergies",
            joinColumns = @JoinColumn(name = "health_profile_id"))
    @Column(name = "name", nullable = false, length = 100)
    @Builder.Default
    Set<String> customAllergies = new LinkedHashSet<>();

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "user_id",
            nullable = false,
            unique = true
    )
    User user;


    @PrePersist
    @PreUpdate
    private void calculateHealthMetrics() {
        calculateBmi();
        calculateBmr();
    }

    private void calculateBmi() {
        if (heightCm == null || weightKg == null || heightCm <= 0) {
            bmi = null;
            return;
        }

        double heightMeter = heightCm / 100.0;

        bmi = weightKg / (heightMeter * heightMeter);
    }

    private void calculateBmr() {
        if (user == null
                || heightCm == null
                || weightKg == null
                || user.getDateOfBirth() == null
                || user.getGender() == null) {
            bmr = null;
            return;
        }

        int age = Period.between(
                user.getDateOfBirth(),
                LocalDate.now()
        ).getYears();

        bmr = switch (user.getGender()) {

            case MALE ->
                    10 * weightKg
                            + 6.25 * heightCm
                            - 5 * age
                            + 5;

            case FEMALE ->
                    10 * weightKg
                            + 6.25 * heightCm
                            - 5 * age
                            - 161;

            default -> null;
        };
    }
}
