package com.healthconnect.auth.dto;

import com.healthconnect.auth.entity.OtpPurpose;
import java.time.LocalDateTime;

public record AuthChallengeResponse(
        String challengeId,
        OtpPurpose purpose,
        LocalDateTime expiresAt,
        String message) {
}
