package ru.university.jewelry.config;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import ru.university.jewelry.dto.JewelryRequest;
import ru.university.jewelry.dto.UserRequest;
import ru.university.jewelry.model.Category;
import ru.university.jewelry.model.MetalType;
import ru.university.jewelry.model.Permission;
import ru.university.jewelry.model.Role;
import ru.university.jewelry.model.User;
import ru.university.jewelry.repository.CategoryRepository;
import ru.university.jewelry.repository.PermissionRepository;
import ru.university.jewelry.repository.RoleRepository;
import ru.university.jewelry.repository.UserRepository;
import ru.university.jewelry.service.JewelryService;
import ru.university.jewelry.service.UserService;

@Component
@RequiredArgsConstructor
@Profile("!test")
public class DataInitializer implements CommandLineRunner {

    private final CategoryRepository categoryRepository;
    private final JewelryService jewelryService;
    private final UserService userService;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        createPermissionsIfNotExists();
        createRolesIfNotExists();
        createUsersIfNotExists();

        if (categoryRepository.count() > 0) {
            return;
        }
        Long rings = categoryRepository.save(Category.builder().name("Кольца").build()).getId();
        Long earrings = categoryRepository.save(Category.builder().name("Серьги").build()).getId();
        Long chains = categoryRepository.save(Category.builder().name("Цепочки").build()).getId();

        jewelryService.create(new JewelryRequest("R-585-0001", "Помолвочное кольцо с бриллиантом", rings,
                MetalType.WHITE_GOLD, 585, new BigDecimal("2.45"), new BigDecimal("17.0"), "бриллиант",
                new BigDecimal("54990"), 3));
        jewelryService.create(new JewelryRequest("R-925-0002", "Кольцо с фианитами", rings,
                MetalType.SILVER, 925, new BigDecimal("1.80"), new BigDecimal("18.0"), "фианит",
                new BigDecimal("2490"), 10));
        jewelryService.create(new JewelryRequest("E-750-0003", "Серьги с сапфирами", earrings,
                MetalType.GOLD, 750, new BigDecimal("3.10"), null, "сапфир",
                new BigDecimal("78500"), 4));
        jewelryService.create(new JewelryRequest("C-585-0004", "Цепочка якорного плетения", chains,
                MetalType.GOLD, 585, new BigDecimal("4.20"), new BigDecimal("50"), null,
                new BigDecimal("32900"), 5));

        try {
            userService.register(new UserRequest("Иванова Анна", "anna@example.com", "+79990000001"));
        } catch (Exception ignored) {
        }
    }

    private void createUsersIfNotExists() {
        if (userRepository.findByUsername("admin").isPresent()) {
            return;
        }

        Role roleAdmin = roleRepository.findByTitle("ADMIN").orElseThrow();
        Role roleUser = roleRepository.findByTitle("USER").orElseThrow();
        Role roleManager = roleRepository.findByTitle("MANAGER").orElseThrow();

        User admin = User.builder()
                .username("admin")
                .password(passwordEncoder.encode("admin"))
                .roles(Set.of(roleAdmin))
                .build();
        userRepository.save(admin);

        User user = User.builder()
                .username("user")
                .password(passwordEncoder.encode("user"))
                .roles(Set.of(roleUser))
                .build();
        userRepository.save(user);

        User manager = User.builder()
                .username("manager")
                .password(passwordEncoder.encode("manager"))
                .roles(Set.of(roleManager))
                .build();
        userRepository.save(manager);
    }

    private void createRolesIfNotExists() {
        if (roleRepository.count() == 0) {
            Role userRole = Role.builder().title("USER").build();
            Role moderatorRole = Role.builder().title("MODERATOR").build();
            Role managerRole = Role.builder().title("MANAGER").build();
            Role adminRole = Role.builder().title("ADMIN").build();

            roleRepository.save(userRole);
            roleRepository.save(managerRole);
            roleRepository.save(moderatorRole);
            roleRepository.save(adminRole);

            Permission jewelryRead = permissionRepository.findByPermissionAndOperation("jewelry", "read").orElseThrow();
            Permission jewelryWrite = permissionRepository.findByPermissionAndOperation("jewelry", "write").orElseThrow();
            Permission jewelryDelete = permissionRepository.findByPermissionAndOperation("jewelry", "delete").orElseThrow();

            userRole.setPermissions(new HashSet<>(Set.of(jewelryRead)));
            managerRole.setPermissions(new HashSet<>(Set.of(jewelryRead, jewelryWrite)));
            adminRole.setPermissions(new HashSet<>(Set.of(jewelryRead, jewelryWrite, jewelryDelete)));

            roleRepository.save(userRole);
            roleRepository.save(managerRole);
            roleRepository.save(adminRole);
        }
    }

    private void createPermissionsIfNotExists() {
        if (permissionRepository.count() == 0) {
            permissionRepository.saveAll(List.of(
                    Permission.builder().permission("jewelry").operation("read").build(),
                    Permission.builder().permission("jewelry").operation("write").build(),
                    Permission.builder().permission("jewelry").operation("delete").build()
            ));
        }
    }
}
