package com.access.user_service.service;

import com.access.user_service.domain.OneTimePasswordType;
import com.access.user_service.domain.OneTimePassword;
import com.access.user_service.domain.PendingSignup;
import com.access.user_service.domain.User;
import com.access.user_service.dto.AuthResponse;
import com.access.user_service.dto.OtpVerificationRequest;
import com.access.user_service.dto.SigninRequest;
import com.access.user_service.dto.SignupRequest;
import com.access.user_service.exception.AuthenticationFailedException;
import com.access.user_service.exception.InvalidOneTimePasswordException;
import com.access.user_service.exception.UserAlreadyExistsException;
import com.access.user_service.repository.OneTimePasswordRepository;
import com.access.user_service.repository.PendingSignupRepository;
import com.access.user_service.repository.UserRepository;
import com.access.user_service.security.JwtService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.concurrent.ThreadLocalRandom;

import static com.access.user_service.utill.LogMaskingUtil.maskEmail;
import static com.access.user_service.utill.LogMaskingUtil.maskIdentifier;
import static com.access.user_service.utill.LogMaskingUtil.maskMobile;

@Slf4j
@RequiredArgsConstructor
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PendingSignupRepository pendingSignupRepository;
    private final OneTimePasswordRepository oneTimePasswordRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Value("${otp.resend.max}")
    private int maxResend;

    @Value("${otps.expire.duration}")
    private int expireDuration;

    @Value("${pending.user.expire.duration}")
    private int pendingUserDuration;

    @Transactional
    public String signup(SignupRequest request) {
        // Reuse existing pending signup; do not create duplicates.
        log.info("Signup processing started for email={}, mobile={}",
                maskEmail(request.email()), maskMobile(request.mobile()));

        if (userRepository.existsByEmailOrMobileNumber(request.email(), request.mobile())) {
            throw new UserAlreadyExistsException();
        }

        PendingSignup pending = pendingSignupRepository
                .findByEmailOrMobileNumber(request.email(), request.mobile())
                .orElse(null);

        if (pending == null) {
            pending = PendingSignup.builder()
                    .name(request.name())
                    .email(request.email())
                    .mobileNumber(request.mobile())
                    .address(request.address())
                    .passwordHash(passwordEncoder.encode(request.password()))
                    .resendCount(0)
                    .createdAt(LocalDateTime.now())
                    .expiresAt(LocalDateTime.now().plusMinutes(pendingUserDuration))
                    .build();

            pending = pendingSignupRepository.save(pending);
            log.info("Pending signup created for email={}", maskEmail(request.email()));
        } else {
            // Update pending data on re‑signup
            pending.setName(request.name());
            pending.setAddress(request.address());
            pending.setPasswordHash(passwordEncoder.encode(request.password()));
            pending.setExpiresAt(LocalDateTime.now().plusMinutes(pendingUserDuration));
            pendingSignupRepository.save(pending);
            log.info("Pending signup reused for email={}", maskEmail(request.email()));
        }
        invalidateOtps(request.email(), request.mobile());
        issueOtps(request.email(), request.mobile());

        return pending.getId();
    }

    @Transactional
    public void verifyOtp(OtpVerificationRequest request) {
        // Verification is only against PendingSignup; User is created after success.
        log.info("Verifying OTPs for signupId={}", request.signupId());

        PendingSignup pending = pendingSignupRepository.findById(request.signupId())
                .orElseThrow(() -> new InvalidOneTimePasswordException("Signup id not found"));

        validateOtp(pending.getEmail(), OneTimePasswordType.EMAIL, request.emailOtp());
        validateOtp(pending.getMobileNumber(), OneTimePasswordType.MOBILE, request.mobileOtp());

        // Persist verified user only after both OTPs pass.
        User user = User.builder()
                .name(pending.getName())
                .email(pending.getEmail())
                .mobileNumber(pending.getMobileNumber())
                .address(pending.getAddress())
                .passwordHash(pending.getPasswordHash())
                .createdAt(LocalDateTime.now())
                .build();

        userRepository.save(user);
        log.info("OTP verified, user created for email={}", maskEmail(pending.getEmail()));

        // Persist verified user only after both OTPs pass.
        oneTimePasswordRepository.deleteByIdentifierAndType(
                pending.getEmail(), OneTimePasswordType.EMAIL);
        oneTimePasswordRepository.deleteByIdentifierAndType(
                pending.getMobileNumber(), OneTimePasswordType.MOBILE);

        pendingSignupRepository.deleteById(request.signupId());
    }

    @Transactional
    public void resendOtp(String signupId) {
        log.info("Resend OTP requested for signupId={}", signupId);

        PendingSignup pending = pendingSignupRepository.findById(signupId)
                .orElseThrow(() -> new InvalidOneTimePasswordException("Signup id not found"));

        // Enforce resend limit to prevent abuse.
        if (pending.getResendCount() >= maxResend) {
            throw new InvalidOneTimePasswordException("Resend limit exceeded");
        }

        // Invalidate old OTPs before sending new ones.
        invalidateOtps(pending.getEmail(), pending.getMobileNumber());

        issueOtps(pending.getEmail(), pending.getMobileNumber());

        pending.setResendCount(pending.getResendCount() + 1);
        pendingSignupRepository.save(pending);

        log.info("OTP resend issued for email={}", maskEmail(pending.getEmail()));
    }

    private void issueOtps(String email, String mobile) {
        // OTPs are short-lived and single-use.
        String emailOtp = generateOtp();
        String mobileOtp = generateOtp();

        oneTimePasswordRepository.save(
                OneTimePassword.builder()
                        .identifier(email)
                        .type(OneTimePasswordType.EMAIL)
                        .code(emailOtp)
                        .expiresAt(LocalDateTime.now().plusMinutes(expireDuration))
                        .build()
        );

        oneTimePasswordRepository.save(
                OneTimePassword.builder()
                        .identifier(mobile)
                        .type(OneTimePasswordType.MOBILE)
                        .code(mobileOtp)
                        .expiresAt(LocalDateTime.now().plusMinutes(expireDuration))
                        .build()
        );

        log.info("OTP issued for email={}, mobile={}, expiresAt={}",
                maskEmail(email), maskMobile(mobile), LocalDateTime.now().plusMinutes(expireDuration));
        // Requirement: print OTPs to console.
        log.info("EMAIL OTP: {}", emailOtp);
        log.info("MOBILE OTP: {}", mobileOtp);
    }

    public AuthResponse signin(SigninRequest request) {
        // Only verified users live in User table. If exists, block signup.
        log.info("Signin processing for identifier={}", maskIdentifier(request.identifier()));
        User user = userRepository
                .findByIdentifier(request.identifier())
                .orElseThrow(() -> new AuthenticationFailedException(
                        "Email or mobile number is invalid"));

        if (!passwordEncoder.matches(
                request.password(), user.getPasswordHash())) {
            throw new AuthenticationFailedException("Password is invalid");
        }

        String token = jwtService.generateToken(user.getEmail());
        log.info("Signin success for identifier={}", maskIdentifier(request.identifier()));

        return new AuthResponse(token);
    }

    private void validateOtp(String identifier, OneTimePasswordType type, String inputOtp) {
        OneTimePassword otp = oneTimePasswordRepository
                .findTopByIdentifierAndTypeOrderByExpiresAtDesc(identifier, type)
                .orElseThrow(() -> new InvalidOneTimePasswordException("OTP not found"));

        if (otp.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new InvalidOneTimePasswordException("OTP expired");
        }

        if (!otp.getCode().equals(inputOtp)) {
            throw new InvalidOneTimePasswordException("OTP incorrect");
        }
    }

    private void invalidateOtps(String email, String mobile) {
        oneTimePasswordRepository.deleteByIdentifierAndType(email, OneTimePasswordType.EMAIL);
        oneTimePasswordRepository.deleteByIdentifierAndType(mobile, OneTimePasswordType.MOBILE);
    }

    private String generateOtp() {
        return String.valueOf(
                ThreadLocalRandom.current().nextInt(100000, 999999)
        );
    }
}
