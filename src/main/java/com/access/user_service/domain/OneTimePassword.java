package com.access.user_service.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "otps")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder
public class OneTimePassword {

    @Id
    @GeneratedValue
    private Long id;

    private String identifier;

    private String code;

    @Enumerated(EnumType.STRING)
    private OneTimePasswordType type;

    private LocalDateTime expiresAt;

    private LocalDateTime usedAt;
}
