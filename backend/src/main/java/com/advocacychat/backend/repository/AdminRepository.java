package com.advocacychat.backend.repository;

import com.advocacychat.backend.model.AdminModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AdminRepository extends JpaRepository<AdminModel, Long> {
    Optional<AdminModel> findByUsuario_Id(Long usuarioId);
}
