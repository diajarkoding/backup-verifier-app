package com.diajarkoding.backupverifier.core.model

enum class ScanSessionState { RUNNING, PAUSED, FINISHED, FAILED }
enum class DirState { PENDING, DONE }
enum class DeleteMethod { TRASH, DELETE_PERMANENT, RESTORE }
enum class DeleteOutcome { PENDING, OK, FAILED, SKIPPED_CHANGED }

/** VERIFIED = hapus terverifikasi (bukti hash di backup). MANUAL_UNVERIFIED = hapus manual file Belum aman, TANPA bukti backup. */
enum class DeleteKind { VERIFIED, MANUAL_UNVERIFIED }
