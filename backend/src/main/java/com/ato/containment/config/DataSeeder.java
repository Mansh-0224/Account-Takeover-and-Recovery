package com.ato.containment.config;

import com.ato.containment.model.Role;
import com.ato.containment.repository.RoleRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/** Creates only the fixed roles required by the application. */
@Component
public class DataSeeder implements CommandLineRunner {

    private final RoleRepository roleRepository;

    public DataSeeder(RoleRepository roleRepository) {
        this.roleRepository = roleRepository;
    }

    @Override
    public void run(String... args) {
        ensureRole("USER", "Normal application user");
        ensureRole("TENANT_ADMIN", "Manages users and security for one tenant");
        ensureRole("SECURITY_ADMIN", "Platform-level security monitor");
    }

    private void ensureRole(String name, String description) {
        if (roleRepository.findById(name).isEmpty()) {
            roleRepository.save(new Role(name, description));
        }
    }
}
