package kz.study.appointment.handler;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import kz.study.appointment.persistence.RegisteredAccounts;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
public class RegistrationController {
    private final RegisteredAccounts accounts;
    private final PasswordEncoder encoder;
    private final UserDetailsService users;

    public RegistrationController(RegisteredAccounts accounts, PasswordEncoder encoder,
                                  UserDetailsService users) {
        this.accounts = accounts;
        this.encoder = encoder;
        this.users = users;
    }

    @Operation(summary = "Create a persistent client account")
    @ApiResponse(responseCode = "201", description = "Account created; sign in with your chosen credentials")
    @ApiResponse(responseCode = "400", description = "Invalid username or password")
    @ApiResponse(responseCode = "409", description = "Username already taken")
    @PostMapping(path = "/api/v1/auth/register", consumes = "application/json", produces = "application/json")
    @ResponseStatus(HttpStatus.CREATED)
    public MeResponse register(@Valid @RequestBody RegisterRequest request) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new RegistrationException(false, "password must be at most 72 UTF-8 bytes");
        }
        rejectExistingUsername(request.username());
        try {
            accounts.create(request.username(), encoder.encode(request.password()));
        } catch (DuplicateKeyException duplicate) {
            throw new RegistrationException(true, "username already exists");
        }
        return new MeResponse(request.username(), List.of("ROLE_CLIENT"));
    }

    private void rejectExistingUsername(String username) {
        try {
            users.loadUserByUsername(username);
        } catch (UsernameNotFoundException available) {
            return;
        }
        throw new RegistrationException(true, "username already exists");
    }
}
