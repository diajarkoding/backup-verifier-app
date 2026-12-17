package com.diajarkoding.backupverifier.core.model

/** Status verifikasi satu file lokal (PRD FR-16 / prompt 4.6). */
enum class FileStatus {
    NOT_IN_MANIFEST,
    SIZE_MATCH,
    PROBABLE_MATCH,
    VERIFIED,
    MISMATCH,
    CHANGED_SINCE_HASH,
    UNREADABLE,
    EXCLUDED,
}
