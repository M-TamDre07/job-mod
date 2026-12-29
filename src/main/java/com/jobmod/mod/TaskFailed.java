package com.jobmod.mod;

/** Tugas tidak bisa dilanjutkan; pesannya disampaikan ke pemain. */
final class TaskFailed extends RuntimeException {
    TaskFailed(String message) { super(message, null, false, false); }
}