package gdd.service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import gdd.dto.AuthDto.RegisterRequest;
import gdd.entity.Role;
import gdd.entity.User;
import gdd.entity.enums.RoleName;
import gdd.repository.RoleRepository;
import gdd.repository.UserRepository;

import java.nio.charset.StandardCharsets;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public void register(RegisterRequest request) {
        createUser(request.username(), request.email(), request.password(), RoleName.ROLE_GAME_DESIGNER);
    }

    User createUser(String username, String email, String password, RoleName roleName) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Пароль слишком длинный. Попробуйте сократить его.");
        }
        Role role = roles.findByName(roleName)
                .orElseThrow(() -> new IllegalStateException("В базе отсутствует роль " + roleName));

        User user = User.builder()
                .username(username)
                .email(email)
                .passwordHash(passwordEncoder.encode(password))
                .build();
        user.getRoles().add(role);
        return users.saveAndFlush(user);
    }

    public UserDetails loadUserByUsername(String username) {
        User user = requireUser(username);
        String[] authorities = user.getRoles().stream()
                .map(Role::getName)
                .map(role -> role == RoleName.ROLE_GAME_DESIGNER ? "ROLE_DESIGNER" : role.name())
                .toArray(String[]::new);

        return org.springframework.security.core.userdetails.User.withUsername(user.getUsername())
                .password(user.getPasswordHash())
                .disabled(!user.isEnabled())
                .authorities(authorities)
                .build();
    }

    public User getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserDetails principal)) {
            throw new AuthenticationCredentialsNotFoundException("Требуется аутентификация");
        }
        return requireUser(principal.getUsername());
    }

    private User requireUser(String username) {
        return users.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("Пользователь не найден"));
    }
}
