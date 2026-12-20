package com.menix.backend.enums;

/** Wire-compatible restriction outcomes. Partial coverage is represented by covered minutes on an AFFECTED line. */
public enum RestrictionClassification {
    AFFECTED,
    UNAFFECTED,
    EXEMPT,
    PENDING_REVIEW
}
