package gdd.service;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import gdd.entity.GameProject;
import gdd.entity.User;
import gdd.entity.enums.RoleName;
import gdd.repository.GameProjectRepository;
import gdd.repository.UserRepository;

@Component
@Profile("dev")
@RequiredArgsConstructor
public class DemoData implements ApplicationRunner {

    private static final String PROJECT_NAME = "Демонстрационная игра";

    private final Environment environment;
    private final UserRepository users;
    private final GameProjectRepository projects;
    private final UserService userService;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String password = environment.getProperty("app.demo.password", "");
        if (password.isBlank() || password.length() < 8) {
            throw new IllegalStateException("Для профиля dev задайте GDD_DEMO_PASSWORD длиной от 8 символов");
        }

        User designer = demoUser("designer", RoleName.ROLE_GAME_DESIGNER, password);
        demoUser("reviewer", RoleName.ROLE_REVIEWER, password);
        demoUser("admin", RoleName.ROLE_ADMIN, password);
        if (!projects.existsByOwnerIdAndName(designer.getId(), PROJECT_NAME)) {
            projects.save(GameProject.builder().name(PROJECT_NAME).owner(designer).build());
        }
    }

    private User demoUser(String username, RoleName role, String password) {
        return users.findByUsername(username).map(existing -> {
            if (!existing.isEnabled() || existing.getRoles().stream().noneMatch(r -> r.getName() == role)) {
                throw new IllegalStateException("Демонстрационная учётная запись конфликтует с существующей: " + username);
            }
            return existing;
        }).orElseGet(() -> userService.createUser(username, username + "@gdd.example.test", password, role));
    }
}
