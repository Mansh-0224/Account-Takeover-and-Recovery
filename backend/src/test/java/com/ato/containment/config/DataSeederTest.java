package com.ato.containment.config;

import com.ato.containment.model.Role;
import com.ato.containment.repository.RoleRepository;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class DataSeederTest {

    @Test
    void initializesRequiredRolesWithoutCreatingSampleAccounts() {
        RoleRepository roles = mock(RoleRepository.class);

        new DataSeeder(roles).run();

        verify(roles, times(3)).save(org.mockito.ArgumentMatchers.any(Role.class));
    }
}
