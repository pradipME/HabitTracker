package com.habitflow.habitflow.service;

import com.habitflow.habitflow.entity.SchedulerLock;
import com.habitflow.habitflow.repository.SchedulerLockRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/** Ensures only one application instance runs each scheduled notification job at a time. */
@Service
public class SchedulerLockService {

    private static final String OWNER = UUID.randomUUID().toString();

    private final SchedulerLockRepository lockRepository;
    private final Clock clock;
    private final TransactionTemplate requiresNewTemplate;

    public SchedulerLockService(
            SchedulerLockRepository lockRepository,
            Clock clock,
            PlatformTransactionManager transactionManager
    ) {
        this.lockRepository = lockRepository;
        this.clock = clock;
        this.requiresNewTemplate = new TransactionTemplate(transactionManager);
        this.requiresNewTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /** Handle returned by a successful {@link #acquire}; only its owner may renew or release it. */
    public record Lease(String lockName, String owner) {
    }

    /** Kept for callers that only need a boolean answer (the lease is still taken and released by them). */
    public boolean tryAcquire(String lockName, Duration lease) {
        return acquire(lockName, lease) != null;
    }

    /**
     * Claims a lease in its own transaction. A unique-key race on the initial insert is caught
     * outside that transaction so the failed insert cannot poison an unrelated outer transaction.
     */
    public Lease acquire(String lockName, Duration lease) {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime until = now.plus(lease);
        try {
            return requiresNewTemplate.<Lease>execute(status -> {
                Optional<SchedulerLock> existing = lockRepository.findByLockNameForUpdate(lockName);
                if (existing.isPresent()) {
                    SchedulerLock lock = existing.get();
                    if (lock.getLockedUntil().isAfter(now)) {
                        return null;
                    }
                    lock.acquire(until, OWNER);
                    lockRepository.save(lock);
                    return new Lease(lockName, OWNER);
                }
                lockRepository.saveAndFlush(new SchedulerLock(lockName, until, OWNER));
                return new Lease(lockName, OWNER);
            });
        } catch (DataIntegrityViolationException exception) {
            // Another instance inserted the row first and owns the current lease.
            return null;
        }
    }

    /** Releases a lease only if the caller still owns it; expired locks are simply shortened to now. */
    public void release(Lease lease) {
        if (lease == null) {
            return;
        }
        requiresNewTemplate.executeWithoutResult(status ->
                lockRepository.findByLockNameForUpdate(lease.lockName())
                        .filter(lock -> lease.owner().equals(lock.getOwner()))
                        .ifPresent(lock -> {
                            lock.acquire(LocalDateTime.now(clock), "");
                            lockRepository.save(lock);
                        }));
    }

    /** Extends a still-valid lease; useful in long job loops. Returns false if ownership was lost. */
    public boolean renew(Lease lease, Duration leaseDuration) {
        if (lease == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(requiresNewTemplate.<Boolean>execute(status -> {
                LocalDateTime now = LocalDateTime.now(clock);
                return lockRepository.findByLockNameForUpdate(lease.lockName())
                        .filter(lock -> lease.owner().equals(lock.getOwner()))
                        .map(lock -> {
                            if (lock.getLockedUntil().isBefore(now)) {
                                return false;
                            }
                            lock.acquire(now.plus(leaseDuration), lease.owner());
                            lockRepository.save(lock);
                            return true;
                        })
                        .orElse(false);
            }));
        } catch (DataIntegrityViolationException exception) {
            return false;
        }
    }
}
