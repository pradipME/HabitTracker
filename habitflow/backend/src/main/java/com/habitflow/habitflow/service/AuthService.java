package com.habitflow.habitflow.service;

import com.habitflow.habitflow.dto.LoginRequest;
import com.habitflow.habitflow.dto.RegisterRequest;
import com.habitflow.habitflow.dto.UserProfileResponse;
import com.habitflow.habitflow.entity.GamificationProfile;
import com.habitflow.habitflow.entity.User;
import com.habitflow.habitflow.exception.DuplicateEmailException;
import com.habitflow.habitflow.exception.InvalidCredentialsException;
import com.habitflow.habitflow.exception.InvalidTokenException;
import com.habitflow.habitflow.exception.UnauthenticatedException;
import com.habitflow.habitflow.repository.GamificationProfileRepository;
import com.habitflow.habitflow.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

@Service
@Transactional
public class AuthService {

    private final UserRepository userRepository;
    private final GamificationProfileRepository gamificationProfileRepository;
    private final PasswordEncoder passwordEncoder;
    /** A real hash so missing-user logins still pay the password-hashing cost. */
    private final String dummyPasswordHash;

    public AuthService(
            UserRepository userRepository,
            GamificationProfileRepository gamificationProfileRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.gamificationProfileRepository = gamificationProfileRepository;
        this.passwordEncoder = passwordEncoder;
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    public UserProfileResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        String fullName = request.fullName().trim();

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateEmailException();
        }

        User user = new User(fullName, email, passwordEncoder.encode(request.password()));

        try {
            User saved = userRepository.saveAndFlush(user);
            gamificationProfileRepository.saveAndFlush(new GamificationProfile(saved));
            return UserProfileResponse.from(saved);
        } catch (DataIntegrityViolationException exception) {
            // The pre-check above is racy; the unique index is the final guard.
            throw new DuplicateEmailException();
        }
    }

    @Transactional(readOnly = true)
    public UserProfileResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());
        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);
        if (user == null) {
            // Keep unknown-email attempts as expensive as wrong-password attempts.
            passwordEncoder.matches(request.password(), dummyPasswordHash);
            throw new InvalidCredentialsException();
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }

        return UserProfileResponse.from(user);
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getProfile(UUID userId) {
        return userRepository.findById(userId)
                .map(UserProfileResponse::from)
                .orElseThrow(UnauthenticatedException::new);
    }

    @Transactional(readOnly = true)
    public long getTokenVersion(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(UnauthenticatedException::new)
                .getTokenVersion();
    }

    /** Rejects tokens issued before the user's most recent password change. */
    @Transactional(readOnly = true)
    public UserProfileResponse getProfileForToken(UUID userId, long tokenVersion) {
        User user = userRepository.findById(userId).orElseThrow(UnauthenticatedException::new);
        if (user.getTokenVersion() != tokenVersion) {
            throw new InvalidTokenException();
        }
        return UserProfileResponse.from(user);
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
