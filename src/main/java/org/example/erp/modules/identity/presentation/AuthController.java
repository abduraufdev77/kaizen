package org.example.erp.modules.identity.presentation;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.example.erp.modules.identity.application.actions.ChangeOwnPassword;
import org.example.erp.modules.identity.application.actions.GetUserByUsername;
import org.example.erp.modules.identity.application.actions.LoginUser;
import org.example.erp.modules.identity.application.commands.ChangeOwnPasswordCommand;
import org.example.erp.modules.identity.application.dto.LoginResultDTO;
import org.example.erp.modules.identity.application.dto.UserDTO;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
class AuthController {
    private final LoginUser loginUser;
    private final GetUserByUsername getUser;
    private final ChangeOwnPassword changeOwnPassword;

    AuthController(LoginUser loginUser, GetUserByUsername getUser, ChangeOwnPassword changeOwnPassword) {
        this.loginUser = loginUser;
        this.getUser = getUser;
        this.changeOwnPassword = changeOwnPassword;
    }

    record LoginRequest(@NotBlank String username, @NotBlank String password) {}

    record ChangePasswordRequest(@NotBlank String currentPassword, @NotBlank @Size(min = 8) String newPassword) {}

    @PostMapping("/login")
    LoginResultDTO login(@RequestBody @Valid LoginRequest r) {
        return loginUser.handle(r.username(), r.password());
    }

    @GetMapping("/me")
    UserDTO me(Authentication auth) {
        return getUser.handle(auth.getName());
    }

    /** Returns a new token for this session: tokens issued before the change stop working. */
    @PutMapping("/password")
    LoginResultDTO changePassword(Authentication auth, @RequestBody @Valid ChangePasswordRequest r) {
        return changeOwnPassword.handle(new ChangeOwnPasswordCommand(auth.getName(), r.currentPassword(), r.newPassword()));
    }
}
