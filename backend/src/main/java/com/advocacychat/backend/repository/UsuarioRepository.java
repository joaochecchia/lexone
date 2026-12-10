package com.advocacychat.backend.repository;

import com.advocacychat.backend.model.UsuarioModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<UsuarioModel, Long> {
    Optional<UserDetails> findByEmail(String email);

    @Query("SELECT u FROM UsuarioModel u WHERE u.email = :email")
    Optional<UsuarioModel> findUsuarioByEmail(@Param("email") String email);

    boolean existsByEmail(String email);
    boolean existsByEmailAndIdNot(String email, Long id);
    boolean existsByNomeIgnoreCase(String nome);
}
