package com.access.user_service.service;

import com.access.user_service.domain.OneTimePassword;
import com.access.user_service.domain.OneTimePasswordType;
import com.access.user_service.domain.PendingSignup;
import com.access.user_service.domain.User;
import com.access.user_service.dto.*;
import com.access.user_service.exception.AuthenticationFailedException;
import com.access.user_service.exception.InvalidOneTimePasswordException;
import com.access.user_service.exception.UserAlreadyExistsException;
import com.access.user_service.repository.OneTimePasswordRepository;
import com.access.user_service.repository.PendingSignupRepository;
import com.access.user_service.repository.UserRepository;
import com.access.user_service.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PendingSignupRepository pendingSignupRepository;

    @Mock
    private OneTimePasswordRepository oneTimePasswordRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AuthService authService;

    private static final SignupRequest VALID_SIGNUP = new SignupRequest(
            "John Doe",
            "john@example.com",
            "9876543210",
            "New York",
            "password123"
    );

    private static final PendingSignup PENDING_SIGNUP = PendingSignup.builder()
            .id("signup-uuid-123")
            .name("John Doe")
            .email("john@example.com")
            .mobileNumber("9876543210")
            .address("New York")
            .passwordHash("hashed")
            .resendCount(0)
            .createdAt(LocalDateTime.now())
            .expiresAt(LocalDateTime.now().plusMinutes(10))
            .build();

    private static final User ACTIVE_USER = User.builder()
            .id(1L)
            .name("John Doe")
            .email("john@example.com")
            .mobileNumber("9876543210")
            .address("New York")
            .passwordHash("hashed")
            .createdAt(LocalDateTime.now())
            .build();

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(authService, "maxResend", 3);
        ReflectionTestUtils.setField(authService, "expireDuration", 5);
        ReflectionTestUtils.setField(authService, "pendingUserDuration", 10);
    }

    @Nested
    @DisplayName("signup")
    class SignupTests {

        @Test
        @DisplayName("creates new pending signup and returns signupId")
        void signup_success_createsPendingAndReturnsSignupId() {
            when(userRepository.existsByEmailOrMobileNumber(anyString(), anyString())).thenReturn(false);
            when(pendingSignupRepository.findByEmailOrMobileNumber(anyString(), anyString()))
                    .thenReturn(Optional.empty());
            when(passwordEncoder.encode(anyString())).thenReturn("hashed");
            when(pendingSignupRepository.save(any(PendingSignup.class))).thenReturn(PENDING_SIGNUP);

            String signupId = authService.signup(VALID_SIGNUP);

            assertThat(signupId).isEqualTo("signup-uuid-123");
            verify(pendingSignupRepository).save(any(PendingSignup.class));
            verify(oneTimePasswordRepository, times(2)).save(any(OneTimePassword.class));
        }

        @Test
        @DisplayName("reuses existing pending signup when same email/mobile")
        void signup_reusesExistingPending_whenSameEmailOrMobile() {
            when(userRepository.existsByEmailOrMobileNumber(anyString(), anyString())).thenReturn(false);
            when(pendingSignupRepository.findByEmailOrMobileNumber(anyString(), anyString()))
                    .thenReturn(Optional.of(PENDING_SIGNUP));
            when(passwordEncoder.encode(VALID_SIGNUP.password())).thenReturn("new-hash");

            String signupId = authService.signup(VALID_SIGNUP);

            assertThat(signupId).isEqualTo("signup-uuid-123");
            assertThat(PENDING_SIGNUP.getName()).isEqualTo(VALID_SIGNUP.name());
            assertThat(PENDING_SIGNUP.getAddress()).isEqualTo(VALID_SIGNUP.address());
            assertThat(PENDING_SIGNUP.getPasswordHash()).isEqualTo("new-hash");

            verify(pendingSignupRepository).save(PENDING_SIGNUP);
            verify(oneTimePasswordRepository, times(2)).save(any(OneTimePassword.class));
        }

        @Test
        @DisplayName("throws when user already exists")
        void signup_throws_whenUserAlreadyExists() {
            when(userRepository.existsByEmailOrMobileNumber(anyString(), anyString())).thenReturn(true);

            assertThatThrownBy(() -> authService.signup(VALID_SIGNUP))
                    .isInstanceOf(UserAlreadyExistsException.class);

            verify(pendingSignupRepository, never()).save(any());
            verify(oneTimePasswordRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("verifyOtp")
    class VerifyOtpTests {

        @Test
        @DisplayName("success creates user and cleans up pending/OTPs")
        void verifyOtp_success_createsUserAndCleansUp() {
            OneTimePassword emailOtp = otp("john@example.com", "123456", OneTimePasswordType.EMAIL);
            OneTimePassword mobileOtp = otp("9876543210", "654321", OneTimePasswordType.MOBILE);

            when(pendingSignupRepository.findById("signup-uuid-123")).thenReturn(Optional.of(PENDING_SIGNUP));
            when(oneTimePasswordRepository.findTopByIdentifierAndTypeOrderByExpiresAtDesc("john@example.com", OneTimePasswordType.EMAIL))
                    .thenReturn(Optional.of(emailOtp));
            when(oneTimePasswordRepository.findTopByIdentifierAndTypeOrderByExpiresAtDesc("9876543210", OneTimePasswordType.MOBILE))
                    .thenReturn(Optional.of(mobileOtp));
            when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

            OtpVerificationRequest request = new OtpVerificationRequest("signup-uuid-123", "123456", "654321");
            authService.verifyOtp(request);

            ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
            verify(userRepository).save(userCaptor.capture());
            User saved = userCaptor.getValue();
            assertThat(saved.getEmail()).isEqualTo("john@example.com");
            assertThat(saved.getMobileNumber()).isEqualTo("9876543210");

            verify(oneTimePasswordRepository).deleteByIdentifierAndType("john@example.com", OneTimePasswordType.EMAIL);
            verify(oneTimePasswordRepository).deleteByIdentifierAndType("9876543210", OneTimePasswordType.MOBILE);
            verify(pendingSignupRepository).deleteById("signup-uuid-123");
        }

        @Test
        @DisplayName("throws when signupId not found")
        void verifyOtp_throws_whenSignupIdNotFound() {
            when(pendingSignupRepository.findById("invalid-id")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> authService.verifyOtp(new OtpVerificationRequest("invalid-id", "123456", "654321")))
                    .isInstanceOf(InvalidOneTimePasswordException.class)
                    .hasMessageContaining("Signup id not found");

            verify(userRepository, never()).save(any());
        }

        @Test
        @DisplayName("throws when email OTP not found")
        void verifyOtp_throws_whenEmailOtpNotFound() {
            when(pendingSignupRepository.findById("signup-uuid-123")).thenReturn(Optional.of(PENDING_SIGNUP));
            when(oneTimePasswordRepository.findTopByIdentifierAndTypeOrderByExpiresAtDesc(anyString(), eq(OneTimePasswordType.EMAIL)))
                    .thenReturn(Optional.empty());

            assertThatThrownBy(() -> authService.verifyOtp(new OtpVerificationRequest("signup-uuid-123", "123456", "654321")))
                    .isInstanceOf(InvalidOneTimePasswordException.class)
                    .hasMessageContaining("OTP not found");

            verify(userRepository, never()).save(any());
        }

        @Test
        @DisplayName("throws when email OTP expired")
        void verifyOtp_throws_whenEmailOtpExpired() {
            OneTimePassword expiredOtp = OneTimePassword.builder()
                    .identifier("john@example.com")
                    .code("123456")
                    .type(OneTimePasswordType.EMAIL)
                    .expiresAt(LocalDateTime.now().minusMinutes(1))
                    .build();

            when(pendingSignupRepository.findById("signup-uuid-123")).thenReturn(Optional.of(PENDING_SIGNUP));
            when(oneTimePasswordRepository.findTopByIdentifierAndTypeOrderByExpiresAtDesc("john@example.com", OneTimePasswordType.EMAIL))
                    .thenReturn(Optional.of(expiredOtp));

            assertThatThrownBy(() -> authService.verifyOtp(new OtpVerificationRequest("signup-uuid-123", "123456", "654321")))
                    .isInstanceOf(InvalidOneTimePasswordException.class)
                    .hasMessageContaining("OTP expired");

            verify(userRepository, never()).save(any());
        }

        @Test
        @DisplayName("throws when email OTP incorrect")
        void verifyOtp_throws_whenEmailOtpIncorrect() {
            OneTimePassword emailOtp = otp("john@example.com", "123456", OneTimePasswordType.EMAIL);

            when(pendingSignupRepository.findById("signup-uuid-123")).thenReturn(Optional.of(PENDING_SIGNUP));
            when(oneTimePasswordRepository.findTopByIdentifierAndTypeOrderByExpiresAtDesc("john@example.com", OneTimePasswordType.EMAIL))
                    .thenReturn(Optional.of(emailOtp));

            assertThatThrownBy(() -> authService.verifyOtp(new OtpVerificationRequest("signup-uuid-123", "999999", "654321")))
                    .isInstanceOf(InvalidOneTimePasswordException.class)
                    .hasMessageContaining("OTP incorrect");

            verify(userRepository, never()).save(any());
        }

        @Test
        @DisplayName("throws when mobile OTP not found")
        void verifyOtp_throws_whenMobileOtpNotFound() {
            OneTimePassword emailOtp = otp("john@example.com", "123456", OneTimePasswordType.EMAIL);

            when(pendingSignupRepository.findById("signup-uuid-123")).thenReturn(Optional.of(PENDING_SIGNUP));
            when(oneTimePasswordRepository.findTopByIdentifierAndTypeOrderByExpiresAtDesc("john@example.com", OneTimePasswordType.EMAIL))
                    .thenReturn(Optional.of(emailOtp));
            when(oneTimePasswordRepository.findTopByIdentifierAndTypeOrderByExpiresAtDesc("9876543210", OneTimePasswordType.MOBILE))
                    .thenReturn(Optional.empty());

            assertThatThrownBy(() -> authService.verifyOtp(new OtpVerificationRequest("signup-uuid-123", "123456", "654321")))
                    .isInstanceOf(InvalidOneTimePasswordException.class)
                    .hasMessageContaining("OTP not found");

            verify(userRepository, never()).save(any());
        }

        @Test
        @DisplayName("throws when mobile OTP incorrect")
        void verifyOtp_throws_whenMobileOtpIncorrect() {
            OneTimePassword emailOtp = otp("john@example.com", "123456", OneTimePasswordType.EMAIL);
            OneTimePassword mobileOtp = otp("9876543210", "654321", OneTimePasswordType.MOBILE);

            when(pendingSignupRepository.findById("signup-uuid-123")).thenReturn(Optional.of(PENDING_SIGNUP));
            when(oneTimePasswordRepository.findTopByIdentifierAndTypeOrderByExpiresAtDesc("john@example.com", OneTimePasswordType.EMAIL))
                    .thenReturn(Optional.of(emailOtp));
            when(oneTimePasswordRepository.findTopByIdentifierAndTypeOrderByExpiresAtDesc("9876543210", OneTimePasswordType.MOBILE))
                    .thenReturn(Optional.of(mobileOtp));

            assertThatThrownBy(() -> authService.verifyOtp(new OtpVerificationRequest("signup-uuid-123", "123456", "999999")))
                    .isInstanceOf(InvalidOneTimePasswordException.class)
                    .hasMessageContaining("OTP incorrect");

            verify(userRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("resendOtp")
    class ResendOtpTests {

        @Test
        @DisplayName("success increments resend count")
        void resendOtp_success_incrementsResendCount() {
            when(pendingSignupRepository.findById("signup-uuid-123")).thenReturn(Optional.of(PENDING_SIGNUP));
            when(pendingSignupRepository.save(any(PendingSignup.class))).thenAnswer(inv -> inv.getArgument(0));

            authService.resendOtp("signup-uuid-123");

            verify(oneTimePasswordRepository, times(2)).deleteByIdentifierAndType(anyString(), any(OneTimePasswordType.class));
            verify(oneTimePasswordRepository, times(2)).save(any(OneTimePassword.class));
            verify(pendingSignupRepository).save(argThat(p -> p.getResendCount() == 1));
        }

        @Test
        @DisplayName("throws when signupId not found")
        void resendOtp_throws_whenSignupIdNotFound() {
            when(pendingSignupRepository.findById("invalid-id")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> authService.resendOtp("invalid-id"))
                    .isInstanceOf(InvalidOneTimePasswordException.class)
                    .hasMessageContaining("Signup id not found");

            verify(oneTimePasswordRepository, never()).save(any());
        }

        @Test
        @DisplayName("throws when resend limit exceeded")
        void resendOtp_throws_whenResendLimitExceeded() {
            PendingSignup exhausted = PendingSignup.builder()
                    .id("signup-uuid-123")
                    .email("john@example.com")
                    .mobileNumber("9876543210")
                    .resendCount(3)
                    .build();

            when(pendingSignupRepository.findById("signup-uuid-123")).thenReturn(Optional.of(exhausted));

            assertThatThrownBy(() -> authService.resendOtp("signup-uuid-123"))
                    .isInstanceOf(InvalidOneTimePasswordException.class)
                    .hasMessageContaining("Resend limit exceeded");

            verify(oneTimePasswordRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("signin")
    class SigninTests {

        @Test
        @DisplayName("success with email returns token")
        void signin_success_withEmail_returnsToken() {
            SigninRequest request = new SigninRequest("john@example.com", "password123");
            when(userRepository.findByIdentifier("john@example.com")).thenReturn(Optional.of(ACTIVE_USER));
            when(passwordEncoder.matches("password123", "hashed")).thenReturn(true);
            when(jwtService.generateToken("john@example.com")).thenReturn("jwt-token");

            AuthResponse response = authService.signin(request);

            assertThat(response.token()).isEqualTo("jwt-token");
        }

        @Test
        @DisplayName("success with mobile returns token")
        void signin_success_withMobile_returnsToken() {
            SigninRequest request = new SigninRequest("9876543210", "password123");
            when(userRepository.findByIdentifier("9876543210")).thenReturn(Optional.of(ACTIVE_USER));
            when(passwordEncoder.matches("password123", "hashed")).thenReturn(true);
            when(jwtService.generateToken("john@example.com")).thenReturn("jwt-token");

            AuthResponse response = authService.signin(request);

            assertThat(response.token()).isEqualTo("jwt-token");
        }

        @Test
        @DisplayName("throws when user not found")
        void signin_throws_whenUserNotFound() {
            SigninRequest request = new SigninRequest("unknown@example.com", "password123");
            when(userRepository.findByIdentifier("unknown@example.com")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> authService.signin(request))
                    .isInstanceOf(AuthenticationFailedException.class)
                    .hasMessageContaining("Email or mobile number is invalid");

            verify(jwtService, never()).generateToken(anyString());
        }

        @Test
        @DisplayName("throws when password invalid")
        void signin_throws_whenPasswordInvalid() {
            SigninRequest request = new SigninRequest("john@example.com", "wrongpassword");
            when(userRepository.findByIdentifier("john@example.com")).thenReturn(Optional.of(ACTIVE_USER));
            when(passwordEncoder.matches("wrongpassword", "hashed")).thenReturn(false);

            assertThatThrownBy(() -> authService.signin(request))
                    .isInstanceOf(AuthenticationFailedException.class)
                    .hasMessageContaining("Password is invalid");

            verify(jwtService, never()).generateToken(anyString());
        }
    }

    private OneTimePassword otp(String identifier, String code, OneTimePasswordType type) {
        return OneTimePassword.builder()
                .identifier(identifier)
                .code(code)
                .type(type)
                .expiresAt(LocalDateTime.now().plusMinutes(5))
                .build();
    }
}
