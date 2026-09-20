package com.nqt.nutelyt_be.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.UuidGenerator;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(
        name = "user_feature_usages",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_user_feature_usage",
                        columnNames = {
                                "user_id",
                                "feature_code",
                                "usage_date"
                        }
                )
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class UserFeatureUsage {
    @Id
    @GeneratedValue
    @UuidGenerator
    UUID id;

    @ManyToOne(
            fetch = FetchType.LAZY,
            optional = false
    )
    @JoinColumn(
            name = "user_id",
            nullable = false
    )
    User user;

    @Column(
            name = "feature_code",
            nullable = false,
            length = 50
    )
    String featureCode;

    @Column(
            name = "usage_date",
            nullable = false
    )
    LocalDate usageDate;

    @Column(
            name = "used_count",
            nullable = false
    )
    @Builder.Default
    Integer usedCount = 0;

    @Version
    Long version;
}
