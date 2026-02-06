package com.access.user_service.utill;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class LogMaskingUtil {

    /**
     * Masks an email address by keeping the first character and the domain.
     * Example: "john.doe@example.com" -> "j***@example.com"
     */
    public static String maskEmail(String email) {
        if (email == null || email.isBlank()) return "null";
        int at = email.indexOf('@');
        if (at <= 1) return "***" + email.substring(at);
        String first = email.substring(0, 1);
        String domain = email.substring(at);
        return first + "***" + domain;
    }

    /**
     * Masks a mobile number by showing only the last 4 digits.
     * Example: "9876543210" -> "****3210"
     */
    public static String maskMobile(String mobile) {
        if (mobile == null || mobile.isBlank()) return "null";
        int len = mobile.length();
        if (len <= 4) return "****";
        return "****" + mobile.substring(len - 4);
    }

    /**
     * Masks either email or mobile based on the input format.
     * If identifier contains '@', it is treated as email, otherwise as mobile.
     */
    public static String maskIdentifier(String identifier) {
        if (identifier == null || identifier.isBlank()) return "null";
        return identifier.contains("@")
                ? maskEmail(identifier)
                : maskMobile(identifier);
    }
}
