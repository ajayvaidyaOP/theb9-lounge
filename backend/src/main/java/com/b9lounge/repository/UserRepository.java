package com.b9lounge.repository;

import com.b9lounge.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {
    Optional<User> findByUsernameIgnoreCase(String username);
    Optional<User> findByEmailIgnoreCase(String email);
    boolean existsByUsernameIgnoreCase(String username);
    boolean existsByEmailIgnoreCase(String email);

    @Query("select distinct p.code from User u join u.role r join r.permissions p where u.id = :userId")
    List<String> findPermissionCodesByUserId(@Param("userId") Long userId);

    @Query("select u from User u where u.roleId = :roleId and u.isActive = true")
    List<User> findActiveByRoleId(@Param("roleId") Long roleId);

    List<User> findByRoleId(Long roleId);
    List<User> findByIsActiveTrue();
}
