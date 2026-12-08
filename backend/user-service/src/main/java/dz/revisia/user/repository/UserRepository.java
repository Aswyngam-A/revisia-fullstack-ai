package dz.revisia.user.repository;

import dz.revisia.user.entity.User;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

    // Spring Data builds the SQL from the method name
    Optional<User> findByEmail(String email);
}
