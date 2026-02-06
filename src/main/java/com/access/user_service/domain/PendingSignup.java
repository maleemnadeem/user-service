package com.access.user_service.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "pending_signups")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder
public class PendingSignup {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id; // signupId used for verification

    @Column(unique = true)
    private String email;

    @Column(unique = true)
    private String mobileNumber;

    private String name;

    private String address;

    private String passwordHash;

    private int resendCount;

    private LocalDateTime expiresAt;

    private LocalDateTime createdAt;
}
