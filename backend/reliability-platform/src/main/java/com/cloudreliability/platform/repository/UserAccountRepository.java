package com.cloudreliability.platform.repository;

import com.cloudreliability.platform.entity.UserAccount;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {
  java.util.Optional<UserAccount> findByEmail(String email);
}
