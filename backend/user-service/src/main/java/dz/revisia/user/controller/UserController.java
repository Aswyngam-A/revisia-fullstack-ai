package dz.revisia.user.controller;

import dz.revisia.user.dto.UserResponse;
import dz.revisia.user.security.CurrentUser;
import dz.revisia.user.service.UserService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public UserResponse me(@RequestHeader(value = "X-User-Id", required = false) String userId,
                           @RequestHeader(value = "X-User-Role", required = false) String role) {
        CurrentUser current = CurrentUser.fromHeaders(userId, role);
        return userService.getById(current.id());
    }
}
