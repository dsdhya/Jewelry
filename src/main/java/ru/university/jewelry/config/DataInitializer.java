package ru.university.jewelry.config;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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

// начальные данные: права, роли, пользователи, демо-каталог.
// Запуск идемпотентный: недостающие права/роли/пользователи создаются, существующие не трогаются.
@Slf4j
@Component
@RequiredArgsConstructor
@Profile("!test")
public class DataInitializer implements CommandLineRunner {

    // все права системы: ресурс -> операции
    private static final Map<String, List<String>> PERMISSIONS = new LinkedHashMap<>();
    // права каждой роли по умолчанию (в формате РЕСУРС:ОПЕРАЦИЯ)
    private static final Map<String, Set<String>> ROLE_PERMISSIONS = new LinkedHashMap<>();

    static {
        PERMISSIONS.put("jewelry", List.of("read", "write", "delete"));
        PERMISSIONS.put("category", List.of("read", "write", "delete"));
        PERMISSIONS.put("order", List.of("read", "write", "delete", "manage"));
        PERMISSIONS.put("user", List.of("read", "write", "delete"));
        PERMISSIONS.put("role", List.of("read", "write", "delete"));
        PERMISSIONS.put("report", List.of("read"));
        PERMISSIONS.put("cart", List.of("read", "write"));

        ROLE_PERMISSIONS.put("USER", Set.of(
                "JEWELRY:READ", "CATEGORY:READ", "ORDER:READ", "ORDER:WRITE", "CART:READ", "CART:WRITE"));
        ROLE_PERMISSIONS.put("MODERATOR", Set.of(
                "JEWELRY:READ", "JEWELRY:WRITE", "CATEGORY:READ", "CATEGORY:WRITE", "ORDER:READ"));
        ROLE_PERMISSIONS.put("MANAGER", Set.of(
                "JEWELRY:READ", "JEWELRY:WRITE", "CATEGORY:READ", "CATEGORY:WRITE",
                "ORDER:READ", "ORDER:WRITE", "ORDER:DELETE", "ORDER:MANAGE", "USER:READ", "REPORT:READ",
                "CART:READ", "CART:WRITE"));
        ROLE_PERMISSIONS.put("ADMIN", null); // null = все права
    }

    private final CategoryRepository categoryRepository;
    private final JewelryService jewelryService;
    private final UserService userService;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(String... args) {
        createPermissions();
        createRoles();
        createUser("admin", "ADMIN");
        createUser("manager", "MANAGER");
        createUser("user", "USER");
        createDemoCatalog();
    }

    private void createPermissions() {
        PERMISSIONS.forEach((resource, operations) -> operations.forEach(operation -> {
            if (!permissionRepository.existsByPermissionAndOperation(resource, operation)) {
                permissionRepository.save(Permission.builder().permission(resource).operation(operation).build());
                log.info("Создано право {}:{}", resource.toUpperCase(), operation.toUpperCase());
            }
        }));
    }

    // новая роль получает права по умолчанию; у существующей добавляются только недостающие
    private void createRoles() {
        List<Permission> all = permissionRepository.findAll();
        ROLE_PERMISSIONS.forEach((title, authorities) -> {
            Role role = roleRepository.findByTitle(title)
                    .orElseGet(() -> {
                        log.info("Создана роль {}", title);
                        return Role.builder().title(title).build();
                    });
            all.stream()
                    .filter(p -> authorities == null || authorities.contains(p.getAuthority()))
                    .forEach(role.getPermissions()::add);
            roleRepository.save(role);
        });
    }

    private void createUser(String username, String roleTitle) {
        if (userRepository.findByUsername(username).isPresent()) {
            return;
        }
        Role role = roleRepository.findByTitle(roleTitle).orElseThrow();
        userRepository.save(User.builder()
                .username(username)
                .password(passwordEncoder.encode(username))
                .roles(new java.util.HashSet<>(Set.of(role)))
                .build());
        log.info("Создан пользователь {} с ролью {}", username, roleTitle);
    }

    private void createDemoCatalog() {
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

        if (!userRepository.existsByEmail("anna@example.com")) {
            userService.register(new UserRequest("Иванова Анна", "anna@example.com", "+79990000001"));
        }
        log.info("Создан демо-каталог: 3 категории, 4 изделия, 1 покупатель");
    }
}
