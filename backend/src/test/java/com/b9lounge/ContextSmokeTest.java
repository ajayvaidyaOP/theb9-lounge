package com.b9lounge;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import com.b9lounge.repository.UserRepository;
import com.b9lounge.repository.MenuItemRepository;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class ContextSmokeTest {

    @Autowired
    UserRepository userRepository;

    @Autowired
    MenuItemRepository menuItemRepository;

    @Test
    void contextLoadsAndSeedDataPresent() {
        assertTrue(userRepository.count() >= 12, "Demo users should be seeded");
        assertTrue(menuItemRepository.count() >= 30, "Demo menu items should be seeded");
    }
}
