package com.habitflow.habitflow.service;

import com.habitflow.habitflow.dto.CategoryResponse;
import com.habitflow.habitflow.dto.HabitPageResponse;
import com.habitflow.habitflow.dto.HabitRequest;
import com.habitflow.habitflow.dto.HabitResponse;
import com.habitflow.habitflow.entity.Habit;
import com.habitflow.habitflow.entity.HabitFrequency;
import com.habitflow.habitflow.entity.HabitStatus;
import com.habitflow.habitflow.entity.User;
import com.habitflow.habitflow.exception.DuplicateHabitNameException;
import com.habitflow.habitflow.exception.HabitNotFoundException;
import com.habitflow.habitflow.exception.InvalidSettingException;
import com.habitflow.habitflow.exception.UnauthenticatedException;
import com.habitflow.habitflow.repository.GoalHabitRepository;
import com.habitflow.habitflow.repository.HabitLogRepository;
import com.habitflow.habitflow.repository.HabitReminderRepository;
import com.habitflow.habitflow.repository.HabitRepository;
import com.habitflow.habitflow.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/** All habit operations are scoped to the authenticated user's id. */
@Service
@Transactional
public class HabitService {

    private static final Map<String, String> SORT_PROPERTIES = Map.of(
            "name", "name",
            "createdAt", "createdAt",
            "status", "status"
    );

    private final HabitRepository habitRepository;
    private final HabitLogRepository habitLogRepository;
    private final GoalHabitRepository goalHabitRepository;
    private final HabitReminderRepository habitReminderRepository;
    private final UserRepository userRepository;
    private final CategoryService categoryService;

    public HabitService(
            HabitRepository habitRepository,
            HabitLogRepository habitLogRepository,
            GoalHabitRepository goalHabitRepository,
            HabitReminderRepository habitReminderRepository,
            UserRepository userRepository,
            CategoryService categoryService
    ) {
        this.habitRepository = habitRepository;
        this.habitLogRepository = habitLogRepository;
        this.goalHabitRepository = goalHabitRepository;
        this.habitReminderRepository = habitReminderRepository;
        this.userRepository = userRepository;
        this.categoryService = categoryService;
    }

    @Transactional(readOnly = true)
    public HabitResponse getHabit(UUID userId, UUID habitId) {
        Habit habit = findOwnedHabit(userId, habitId);
        return HabitResponse.from(habit, categoryService.resolve(userId, habit.getCategory()));
    }

    @Transactional(readOnly = true)
    public HabitPageResponse listHabits(
            UUID userId,
            int page,
            int size,
            String search,
            String category,
            HabitStatus status,
            String sortBy,
            String direction
    ) {
        if (page < 0) {
            throw new InvalidSettingException("Page must be 0 or greater.");
        }
        if (size < 1 || size > 100) {
            throw new InvalidSettingException("Page size must be between 1 and 100.");
        }
        String property = SORT_PROPERTIES.get(sortBy);
        if (property == null) {
            throw new InvalidSettingException("Unsupported sort field: " + sortBy);
        }
        Sort.Direction sortDirection = "asc".equalsIgnoreCase(direction)
                ? Sort.Direction.ASC
                : "desc".equalsIgnoreCase(direction)
                        ? Sort.Direction.DESC
                        : null;
        if (sortDirection == null) {
            throw new InvalidSettingException("Sort direction must be 'asc' or 'desc'.");
        }

        // Resolving here also rejects another user's custom-category id.
        final String categoryValue = category == null || category.isBlank()
                ? null
                : categoryService.resolve(userId, category).id();

        Specification<Habit> specification = (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            // This predicate is mandatory on every list query: no cross-user reads.
            predicates.add(builder.equal(root.get("user").get("id"), userId));
            if (search != null && !search.isBlank()) {
                // '!' is used as the LIKE escape character; it is portable across the
                // H2 tests and MySQL. Escape the escape character first so a literal
                // '!', '%' or '_' in the search text stays a literal.
                String escaped = search.trim().toLowerCase(Locale.ROOT)
                        .replace("!", "!!")
                        .replace("%", "!%")
                        .replace("_", "!_");
                predicates.add(builder.like(
                        builder.lower(root.get("name")),
                        "%" + escaped + "%",
                        '!'
                ));
            }
            if (categoryValue != null) {
                predicates.add(builder.equal(root.get("category"), categoryValue));
            }
            if (status != null) {
                predicates.add(builder.equal(root.get("status"), status));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };

        PageRequest pageable = PageRequest.of(page, size, Sort.by(sortDirection, property));
        Map<String, CategoryResponse> categoryCache = new HashMap<>();
        return HabitPageResponse.from(
                habitRepository.findAll(specification, pageable).map(habit -> {
                    CategoryResponse resolved = categoryCache.computeIfAbsent(
                            habit.getCategory(), value -> categoryService.resolve(userId, value));
                    return HabitResponse.from(habit, resolved);
                })
        );
    }

    public HabitResponse createHabit(UUID userId, HabitRequest request) {
        User user = requireUser(userId);
        String name = request.name().trim();
        ensureNameAvailable(userId, name, null);
        CategoryResponse category = categoryService.resolve(userId, request.category());

        Habit habit = new Habit(
                user,
                name,
                cleanDescription(request.description()),
                category.id(),
                request.icon().toLowerCase(Locale.ROOT),
                request.color().toUpperCase(Locale.ROOT),
                request.frequency(),
                normalizedWeekdays(request.frequency(), request.weekdays()),
                request.startDate(),
                request.endDate()
        );
        return HabitResponse.from(saveHabit(habit), category);
    }

    public HabitResponse updateHabit(UUID userId, UUID habitId, HabitRequest request) {
        Habit habit = findOwnedHabit(userId, habitId);
        String name = request.name().trim();
        ensureNameAvailable(userId, name, habitId);
        CategoryResponse category = categoryService.resolve(userId, request.category());

        habit.updateDetails(
                name,
                cleanDescription(request.description()),
                category.id(),
                request.icon().toLowerCase(Locale.ROOT),
                request.color().toUpperCase(Locale.ROOT),
                request.frequency(),
                normalizedWeekdays(request.frequency(), request.weekdays()),
                request.startDate(),
                request.endDate()
        );
        return HabitResponse.from(saveHabit(habit), category);
    }

    public void deleteHabit(UUID userId, UUID habitId) {
        Habit habit = findOwnedHabit(userId, habitId);
        // Clear dependent rows first so the foreign keys never block a valid habit deletion.
        habitLogRepository.deleteAllByHabitIdAndUserId(habitId, userId);
        goalHabitRepository.deleteAllByHabitId(habitId);
        habitReminderRepository.deleteAllByHabitId(habitId);
        habitRepository.delete(habit);
    }

    public HabitResponse archiveHabit(UUID userId, UUID habitId) {
        Habit habit = findOwnedHabit(userId, habitId);
        habit.setStatus(HabitStatus.ARCHIVED);
        return HabitResponse.from(
                saveHabit(habit),
                categoryService.resolve(userId, habit.getCategory())
        );
    }

    public HabitResponse restoreHabit(UUID userId, UUID habitId) {
        Habit habit = findOwnedHabit(userId, habitId);
        habit.setStatus(HabitStatus.ACTIVE);
        return HabitResponse.from(
                saveHabit(habit),
                categoryService.resolve(userId, habit.getCategory())
        );
    }

    private Habit findOwnedHabit(UUID userId, UUID habitId) {
        return habitRepository.findByIdAndUserId(habitId, userId)
                .orElseThrow(HabitNotFoundException::new);
    }

    private User requireUser(UUID userId) {
        return userRepository.findById(userId).orElseThrow(UnauthenticatedException::new);
    }

    private void ensureNameAvailable(UUID userId, String name, UUID currentHabitId) {
        boolean exists = currentHabitId == null
                ? habitRepository.existsByUserIdAndNameIgnoreCase(userId, name)
                : habitRepository.existsByUserIdAndNameIgnoreCaseAndIdNot(userId, name, currentHabitId);
        if (exists) {
            throw new DuplicateHabitNameException();
        }
    }

    private Habit saveHabit(Habit habit) {
        try {
            return habitRepository.saveAndFlush(habit);
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateHabitNameException();
        }
    }

    private String cleanDescription(String description) {
        if (description == null || description.isBlank()) {
            return null;
        }
        return description.trim();
    }

    private Collection<DayOfWeek> normalizedWeekdays(
            HabitFrequency frequency,
            Set<DayOfWeek> weekdays
    ) {
        if (frequency == HabitFrequency.DAILY || weekdays == null || weekdays.isEmpty()) {
            return Collections.emptySet();
        }
        return new TreeSet<>(weekdays);
    }
}
