package com.habitflow.habitflow.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** Database-backed lease shared by every application instance running a scheduled job. */
@Entity
@Table(name = "scheduler_locks")
public class SchedulerLock {

    @Id
    @Column(name = "lock_name", nullable = false, updatable = false, length = 80)
    private String lockName;

    @Column(name = "locked_until", nullable = false)
    private LocalDateTime lockedUntil;

    @Column(name = "owner", nullable = false, length = 120)
    private String owner;

    protected SchedulerLock() {
        // Required by JPA.
    }

    public SchedulerLock(String lockName, LocalDateTime lockedUntil, String owner) {
        this.lockName = lockName;
        this.lockedUntil = lockedUntil;
        this.owner = owner;
    }

    public String getLockName() {
        return lockName;
    }

    public LocalDateTime getLockedUntil() {
        return lockedUntil;
    }

    public String getOwner() {
        return owner;
    }

    public void acquire(LocalDateTime until, String owner) {
        this.lockedUntil = until;
        this.owner = owner;
    }
}
