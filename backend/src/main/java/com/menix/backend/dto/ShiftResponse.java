package com.menix.backend.dto;

import com.menix.backend.enums.EvidenceStatus;
import com.menix.backend.enums.PayStatus;
import com.menix.backend.model.RestrictionReference;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record ShiftResponse(String shiftId, String siteId, LocalDate workDate, Instant startAt, Instant endAt,
                            int scheduledWorkingMinutes, int affectedMinutes, Long expectedCancelledPayPaise, String classification, EvidenceStatus verificationStatus,
                            PayStatus payStatus, int evidenceVersion, List<RestrictionReference> applicableOrders,
                            Long lossPaise, String reasonCode) { }
