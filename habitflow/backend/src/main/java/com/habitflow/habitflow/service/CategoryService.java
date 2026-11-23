package com.habitflow.habitflow.service;

import com.habitflow.habitflow.dto.CategoryRequest;
import com.habitflow.habitflow.dto.CategoryResponse;
import com.habitflow.habitflow.entity.CustomCategory;
import com.habitflow.habitflow.entity.Habit;
import com.habitflow.habitflow.entity.User;
import com.habitflow.habitflow.exception.CategoryInUseException;
import com.habitflow.habitflow.exception.CategoryNotFoundException;
import com.habitflow.habitflow.exception.DuplicateCategoryNameException;
import com.habitflow.habitflow.exception.InvalidSettingException;
import com.habitflow.habitflow.exception.UnauthenticatedException;
import com.habitflow.habitflow.repository.CustomCategoryRepository;
import com.habitflow.habitflow.repository.HabitRepository;
import com.habitflow.habitflow.repository.UserRepository;
import com.habitflow.habitflow.util.DefaultCategories;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Custom categories plus resolution of the built-in categories used by habits. */
@Service
@Transactional
public class CategoryService {

    private final CustomCategoryRepository categoryRepository;
    private final HabitRepository habitRepository;
    private final UserRepository userRepository;

    public CategoryService(
            CustomCategoryRepository categoryRepository,
            HabitRepository habitRepository,
            UserRepository userRepository
    ) {
        this.categoryRepository = categoryRepository;
        this.habitRepository = habitRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> listCategories(UUID userId) {
        List<CategoryResponse> categories = new ArrayList<>(
                DefaultCategories.ALL.stream().map(CategoryResponse::fromDefault).toList()
        );
        categoryRepository.findAllByUserIdOrderByNameAsc(userId).stream()
                .map(CategoryResponse::from)
                .forEach(categories::add);
        return categories;
    }

    public CategoryResponse createCategory(UUID userId, CategoryRequest request) {
        String name = normalizeName(request.name());
        ensureNameAvailable(userId, name, null);

        CustomCategory category = new CustomCategory(
                requireUser(userId),
                name,
                request.icon().toLowerCase(Locale.ROOT),
                request.color().toUpperCase(Locale.ROOT)
        );
        return CategoryResponse.from(save(category));
    }

    public CategoryResponse updateCategory(UUID userId, UUID categoryId, CategoryRequest request) {
        CustomCategory category = findOwnedCategory(userId, categoryId);
        String name = normalizeName(request.name());
        ensureNameAvailable(userId, name, categoryId);

        category.updateDetails(
                name,
                request.icon().toLowerCase(Locale.ROOT),
                request.color().toUpperCase(Locale.ROOT)
        );
        return CategoryResponse.from(save(category));
    }

    /** Deletes a custom category, optionally moving dependent habits to a valid replacement first. */
    public void deleteCategory(UUID userId, UUID categoryId, String reassignTo) {
        CustomCategory category = findOwnedCategory(userId, categoryId);
        String categoryValue = category.getId().toString();
        List<Habit> dependents = habitRepository.findAllByUserIdAndCategory(userId, categoryValue);

        if (dependents.isEmpty()) {
            categoryRepository.delete(category);
            return;
        }

        boolean hasReplacement = reassignTo != null && !reassignTo.isBlank();
        if (!hasReplacement) {
            throw new CategoryInUseException(dependents.size());
        }

        CategoryResponse replacement = resolve(userId, reassignTo);
        if (replacement.id().equals(categoryValue)) {
            throw new InvalidSettingException("Choose a different replacement category.");
        }

        for (Habit habit : dependents) {
            habit.setCategory(replacement.id());
        }
        habitRepository.saveAll(dependents);
        categoryRepository.delete(category);
    }

    /** Resolves a stored/default category value to its display details, enforcing ownership. */
    @Transactional(readOnly = true)
    public CategoryResponse resolve(UUID userId, String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidSettingException("Choose a category.");
        }
        String candidate = value.trim();

        DefaultCategories.DefaultCategory builtIn = DefaultCategories.findByValue(candidate);
        if (builtIn != null) {
            return CategoryResponse.fromDefault(builtIn);
        }

        UUID customId;
        try {
            customId = UUID.fromString(candidate);
        } catch (IllegalArgumentException exception) {
            throw new InvalidSettingException("Unknown category: " + candidate);
        }
        return CategoryResponse.from(findOwnedCategory(userId, customId));
    }

    private CustomCategory findOwnedCategory(UUID userId, UUID categoryId) {
        return categoryRepository.findByIdAndUserId(categoryId, userId)
                .orElseThrow(CategoryNotFoundException::new);
    }

    private User requireUser(UUID userId) {
        return userRepository.findById(userId).orElseThrow(UnauthenticatedException::new);
    }

    private String normalizeName(String name) {
        return name.trim();
    }

    private void ensureNameAvailable(UUID userId, String name, UUID currentCategoryId) {
        if (DefaultCategories.isReservedName(name)) {
            throw new DuplicateCategoryNameException();
        }
        boolean exists = currentCategoryId == null
                ? categoryRepository.existsByUserIdAndNameIgnoreCase(userId, name)
                : categoryRepository.existsByUserIdAndNameIgnoreCaseAndIdNot(
                        userId, name, currentCategoryId);
        if (exists) {
            throw new DuplicateCategoryNameException();
        }
    }

    private CustomCategory save(CustomCategory category) {
        try {
            return categoryRepository.saveAndFlush(category);
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateCategoryNameException();
        }
    }
}
