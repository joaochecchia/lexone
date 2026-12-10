package com.advocacychat.backend.service;

import com.advocacychat.backend.exceptions.NotFindObjectByIdentifierException;
import com.advocacychat.backend.exceptions.UniqueFieldException;
import com.advocacychat.backend.model.AdminModel;
import com.advocacychat.backend.repository.AdminRepository;
import com.advocacychat.backend.repository.UsuarioRepository;
import com.advocacychat.backend.response.AdminResponse;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final AdminRepository adminRepository;
    private final UsuarioRepository usuarioRepository;

    public List<AdminResponse> findAllAdmins() {
        return adminRepository.findAll()
                .stream()
                .map(AdminResponse::fromModel)
                .toList();
    }

    public AdminResponse findAdminByUsuarioId(Long usuarioId) {
        AdminModel admin = adminRepository.findByUsuario_Id(usuarioId)
                .orElseThrow(() -> new NotFindObjectByIdentifierException(
                        "Admin com usuarioId " + usuarioId + " não existe."
                ));
        return AdminResponse.fromModel(admin);
    }

    @Transactional
    public AdminResponse updateAdminById(Long adminId, Map<String, String> fields) {
        AdminModel admin = adminRepository.findById(adminId)
                .orElseThrow(() -> new NotFindObjectByIdentifierException(
                        "Admin com id " + adminId + " não existe."
                ));

        if (admin.getUsuario() != null) {
            if (fields.get("nome") != null) admin.getUsuario().setNome(fields.get("nome"));
            if (fields.get("email") != null) {
                if (usuarioRepository.existsByEmailAndIdNot(fields.get("email"), admin.getUsuario().getId())) {
                    throw new UniqueFieldException("email", "E-mail já cadastrado.");
                }
                admin.getUsuario().setEmail(fields.get("email"));
            }
        }

        return AdminResponse.fromModel(adminRepository.save(admin));
    }

    @Transactional
    public Long deleteAdminById(Long adminId) {
        AdminModel admin = adminRepository.findById(adminId)
                .orElseThrow(() -> new NotFindObjectByIdentifierException(
                        "Admin com id " + adminId + " não existe."
                ));

        Long usuarioId = admin.getUsuario() != null ? admin.getUsuario().getId() : null;

        adminRepository.delete(admin);

        if (usuarioId != null) {
            usuarioRepository.deleteById(usuarioId);
        }

        return adminId;
    }
}
