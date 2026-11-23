package com.habitflow.habitflow.repository;

import com.habitflow.habitflow.entity.SchedulerLock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SchedulerLockRepository extends JpaRepository<SchedulerLock, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select lock from SchedulerLock lock where lock.lockName = :lockName")
    Optional<SchedulerLock> findByLockNameForUpdate(@Param("lockName") String lockName);
}
