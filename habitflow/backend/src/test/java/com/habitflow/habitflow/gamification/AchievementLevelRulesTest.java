package com.habitflow.habitflow.gamification;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Verifies the transparent cumulative-XP ladder used by every gamification response. */
class AchievementLevelRulesTest {

    @Test
    void levelThresholdsMatchThePublishedFormula() {
        assertThat(AchievementLevelRules.thresholdForLevel(1)).isZero();
        assertThat(AchievementLevelRules.thresholdForLevel(2)).isEqualTo(80);
        assertThat(AchievementLevelRules.thresholdForLevel(3)).isEqualTo(240);
        assertThat(AchievementLevelRules.thresholdForLevel(4)).isEqualTo(480);

        assertThat(AchievementLevelRules.levelFor(0)).isEqualTo(1);
        assertThat(AchievementLevelRules.levelFor(79)).isEqualTo(1);
        assertThat(AchievementLevelRules.levelFor(80)).isEqualTo(2);
        assertThat(AchievementLevelRules.levelFor(239)).isEqualTo(2);
        assertThat(AchievementLevelRules.levelFor(240)).isEqualTo(3);
        assertThat(AchievementLevelRules.levelFor(4400)).isEqualTo(11);
    }

    @Test
    void levelProgressIsReportedAgainstTheNextThreshold() {
        assertThat(AchievementLevelRules.xpIntoLevel(100)).isEqualTo(20);
        assertThat(AchievementLevelRules.nextLevelThreshold(100)).isEqualTo(240);
        assertThat(AchievementLevelRules.xpToNextLevel(100)).isEqualTo(140);
        assertThat(AchievementLevelRules.progressToNextLevelPercentage(100))
                .isEqualTo(12.5);
        assertThat(AchievementLevelRules.progressToNextLevelPercentage(0)).isZero();
    }
}
