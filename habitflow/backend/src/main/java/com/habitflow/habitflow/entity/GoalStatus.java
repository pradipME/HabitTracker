package com.habitflow.habitflow.entity;

/** Lifecycle of a goal. COMPLETED and FAILED are derived from real progress. */
public enum GoalStatus {
    ACTIVE,
    COMPLETED,
    FAILED,
    CANCELLED
}
