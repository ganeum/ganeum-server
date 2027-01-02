package com.ganeum.account.entity;

import com.ganeum.account.UsageKind;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "daily_usage")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DailyUsage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private long accountId;

    private LocalDate usageDate;

    @Enumerated(EnumType.STRING)
    private UsageKind kind;

    private int used;
}
