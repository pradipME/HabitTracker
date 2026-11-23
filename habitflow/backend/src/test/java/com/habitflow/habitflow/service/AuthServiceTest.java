package com.habitflow.habitflow.service;

import com.habitflow.habitflow.dto.LoginRequest;
import com.habitflow.habitflow.dto.RegisterRequest;
import com.habitflow.habitflow.dto.UserProfileResponse;
import com.habitflow.habitflow.entity.User;
import com.habitflow.habitflow.exception.DuplicateEmailException;
import com.habitflow.habitflow.exception.InvalidCredentialsException;
import com.habitflow.habitflow.repository.GamificationProfileRepository;
import com.habitflow.habitflow.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private GamificationProfileRepository gamificationProfileRepository;

    private PasswordEncoder passwordEncoder;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder(4);
        authService = new AuthService(userRepository, gamificationProfileRepository, passwordEncoder);
    }

    @Test
    void registerHashesPasswordNormalizesEmailAndReturnsProfile() {
        when(userRepository.existsByEmailIgnoreCase("alex@example.com")).thenReturn(false);
        when(userRepository.saveAndFlush(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UserProfileResponse response = authService.register(
                new RegisterRequest("  Alex Morgan  ", "  Alex@Example.com  ", "password123")
        );

        assertThat(response.fullName()).isEqualTo("Alex Morgan");
        assertThat(response.email()).isEqualTo("alex@example.com");
        assertThat(response.id()).isNotNull();
        assertThat(response.createdAt()).isNotNull();

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(userCaptor.capture());
        User saved = userCaptor.getValue();
        assertThat(saved.getPasswordHash())
                .isNotEqualTo("password123")
                .startsWith("$2");
        assertThat(passwordEncoder.matches("password123", saved.getPasswordHash())).isTrue();
    }

    @Test
    void registerRejectsDuplicateEmailWithoutSaving() {
        when(userRepository.existsByEmailIgnoreCase("alex@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("Alex Morgan", "alex@example.com", "password123")
        ))
                .isInstanceOf(DuplicateEmailException.class)
                .hasMessageContaining("already exists");

        verify(userRepository, never()).saveAndFlush(any(User.class));
    }

    @Test
    void registerTranslatesUniqueConstraintRaceIntoDuplicateEmailError() {
        when(userRepository.existsByEmailIgnoreCase("alex@example.com")).thenReturn(false);
        when(userRepository.saveAndFlush(any(User.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key"));

        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("Alex Morgan", "alex@example.com", "password123")
        )).isInstanceOf(DuplicateEmailException.class);
    }

    @Test
    void loginReturnsProfileForValidCredentials() {
        User user = new User("Alex Morgan", "alex@example.com", passwordEncoder.encode("password123"));
        when(userRepository.findByEmailIgnoreCase("alex@example.com")).thenReturn(Optional.of(user));

        UserProfileResponse response = authService.login(
                new LoginRequest("Alex@Example.com", "password123")
        );

        assertThat(response.id()).isEqualTo(user.getId());
        assertThat(response.fullName()).isEqualTo("Alex Morgan");
        assertThat(response.email()).isEqualTo("alex@example.com");
        verify(userRepository).findByEmailIgnoreCase("alex@example.com");
    }

    @Test
    void loginRejectsUnknownEmail() {
        when(userRepository.findByEmailIgnoreCase("missing@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(
                new LoginRequest("missing@example.com", "password123")
        )).isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void loginRejectsUnknownEmailAfterDummyPasswordCheck() {
        String dummyHash = "$2a$04$dummyhashforunknownemailcheck";
        PasswordEncoder mockEncoder = mock(PasswordEncoder.class);
        when(mockEncoder.encode(any(CharSequence.class))).thenReturn(dummyHash);
        AuthService service = new AuthService(userRepository, gamificationProfileRepository, mockEncoder);
        when(userRepository.findByEmailIgnoreCase("missing@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login(
                new LoginRequest("missing@example.com", "password123")
        )).isInstanceOf(InvalidCredentialsException.class);

        verify(mockEncoder).matches("password123", dummyHash);
    }

    @Test
    void loginRejectsWrongPassword() {
        User user = new User("Alex Morgan", "alex@example.com", passwordEncoder.encode("correct-horse"));
        when(userRepository.findByEmailIgnoreCase("alex@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(
                new LoginRequest("alex@example.com", "wrong-password")
        )).isInstanceOf(InvalidCredentialsException.class);
    }
}
