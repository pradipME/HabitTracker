package com.habitflow.habitflow.gamification;

import com.habitflow.habitflow.entity.Achievement;
import com.habitflow.habitflow.repository.AchievementRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Idempotently seeds the immutable achievement catalogue on every startup. */
@Component
public class AchievementSeeder implements ApplicationRunner {

    private final AchievementRepository achievementRepository;

    public AchievementSeeder(AchievementRepository achievementRepository) {
        this.achievementRepository = achievementRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        for (AchievementCatalog definition : AchievementCatalog.values()) {
            Achievement achievement = achievementRepository.findByCode(definition.code())
                    .orElseGet(definition::toEntity);
            achievement.updateDefinition(
                    definition.code(),
                    definition.displayName(),
                    definition.description(),
                    definition.icon(),
                    definition.category(),
                    definition.xpReward(),
                    definition.criteria(),
                    definition.criteriaTarget(),
                    definition.criteriaDescription(),
                    definition.sortOrder()
            );
            achievementRepository.save(achievement);
        }
    }
}
