package com.access.user_service.utill;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LogMaskingUtilTest {

    @Test
    void maskEmail_masksCorrectly() {
        assertEquals("j***@example.com", LogMaskingUtil.maskEmail("john@example.com"));
    }

    @Test
    void maskEmail_handlesShortOrInvalid() {
        assertEquals("***@", LogMaskingUtil.maskEmail("@"));
    }

    @Test
    void maskMobile_masksCorrectly() {
        assertEquals("****3210", LogMaskingUtil.maskMobile("9876543210"));
    }

    @Test
    void maskIdentifier_dispatchesByFormat() {
        assertEquals("j***@example.com", LogMaskingUtil.maskIdentifier("john@example.com"));
        assertEquals("****3210", LogMaskingUtil.maskIdentifier("9876543210"));
    }
}
