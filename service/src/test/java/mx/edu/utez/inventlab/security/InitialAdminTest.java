package mx.edu.utez.inventlab.security;

import mx.edu.utez.inventlab.users.User;
import mx.edu.utez.inventlab.users.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class InitialAdminTest {
    @Test
    void createsOnlyWhenNoUsersExist() {
        UserRepository users = mock(UserRepository.class);
        when(users.count()).thenReturn(0L, 1L);
        InitialAdmin initializer = new InitialAdmin(users, new BCryptPasswordEncoder(), "admin", "temporary-password");
        initializer.run(null);
        initializer.run(null);
        verify(users, times(1)).save(any(User.class));
    }
}
