package com.harborflow.auth.service;

import com.harborflow.auth.dto.AuthRequest;
import com.harborflow.auth.dto.AuthResponse;
import com.harborflow.auth.model.User;
import com.harborflow.auth.repository.UserRepository;
import com.harborflow.auth.util.JwtUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtUtil jwtUtil;

    @InjectMocks
    private AuthService authService;

    @Test
    void register_createsUserAndReturnsToken() {
        AuthRequest request = new AuthRequest();
        request.setUsername("gateops1");
        request.setPassword("Pass@123");
        request.setRole("GATE_STAFF");

        when(userRepository.findByUsername("gateops1")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("Pass@123")).thenReturn("encoded-pass");
        when(jwtUtil.generateToken("gateops1", "GATE_STAFF")).thenReturn("jwt-token");

        AuthResponse response = authService.register(request);

        assertThat(response.getToken()).isEqualTo("jwt-token");
        assertThat(response.getUsername()).isEqualTo("gateops1");
        assertThat(response.getRole()).isEqualTo("GATE_STAFF");
    }

    @Test
    void login_withValidCredentials_returnsToken() {
        AuthRequest request = new AuthRequest();
        request.setUsername("admin");
        request.setPassword("secret");

        User user = new User("admin", "encoded-secret", "ADMIN");
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("secret", "encoded-secret")).thenReturn(true);
        when(jwtUtil.generateToken("admin", "ADMIN")).thenReturn("admin-jwt");

        AuthResponse response = authService.login(request);

        assertThat(response.getToken()).isEqualTo("admin-jwt");
        assertThat(response.getRole()).isEqualTo("ADMIN");
    }

    @Test
    void login_withWrongPassword_throwsException() {
        AuthRequest request = new AuthRequest();
        request.setUsername("admin");
        request.setPassword("wrong");

        User user = new User("admin", "encoded-secret", "ADMIN");
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "encoded-secret")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid username or password");
    }
}
