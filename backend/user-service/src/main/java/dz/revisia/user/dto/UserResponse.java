package dz.revisia.user.dto;

import dz.revisia.user.entity.User;

// Never expose the password hash: only these fields leave the service
public record UserResponse(Long id, String email, String fullName, String role) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getFullName(), user.getRole().name());
    }
}
