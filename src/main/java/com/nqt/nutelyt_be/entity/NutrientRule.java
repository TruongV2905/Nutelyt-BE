package com.nqt.nutelyt_be.entity;

import com.nqt.nutelyt_be.constant.NutrientComparison;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;
import java.math.BigDecimal;
import java.util.*;

@Entity
@Table(name = "nutrient_rules")
@Getter @Setter @NoArgsConstructor
public class NutrientRule {
    @Id @GeneratedValue @UuidGenerator
    private UUID id;
    @Column(nullable = false, unique = true, length = 100)
    private String code;
    @Column(nullable = false, length = 50)
    private String nutrientCode;
    @Column(nullable = false, length = 20)
    private String unit;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 10)
    private NutrientComparison comparison = NutrientComparison.ABOVE;
    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal referencePerMeal;
    @ElementCollection
    @CollectionTable(name = "nutrient_rule_conditions", joinColumns = @JoinColumn(name = "rule_id"))
    @Column(name = "condition_code", nullable = false, length = 50)
    private Set<String> conditionCodes = new LinkedHashSet<>();
    @ElementCollection
    @CollectionTable(name = "nutrient_rule_goals", joinColumns = @JoinColumn(name = "rule_id"))
    @Column(name = "goal_code", nullable = false, length = 50)
    private Set<String> goalCodes = new LinkedHashSet<>();
    @Column(nullable = false)
    private Integer penalty = 15;
    @Column(name = "reference_text", nullable = false, length = 1000)
    private String reference;
}
