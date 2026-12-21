package com.digiledger.backend.model.enums;

/** 数字会员到期提醒色级（严格按优先级判定）。 */
public enum MembershipExpireLevel {
    NORMAL,
    MUTED,
    OVERDUE,
    URGENT,
    SOON_30,
    SOON_90
}
