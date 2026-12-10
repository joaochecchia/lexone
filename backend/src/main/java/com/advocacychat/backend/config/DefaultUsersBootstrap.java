package com.advocacychat.backend.config;

import com.advocacychat.backend.enums.Role;
import com.advocacychat.backend.model.AdminModel;
import com.advocacychat.backend.model.DonoModel;
import com.advocacychat.backend.model.EscritorioModel;
import com.advocacychat.backend.model.UsuarioModel;
import com.advocacychat.backend.repository.AdminRepository;
import com.advocacychat.backend.repository.DonoRepository;
import com.advocacychat.backend.repository.EscritorioRepository;
import com.advocacychat.backend.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Slf4j
public class DefaultUsersBootstrap implements ApplicationRunner {

    private final UsuarioRepository usuarioRepository;
    private final AdminRepository adminRepository;
    private final DonoRepository donoRepository;
    private final EscritorioRepository escritorioRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.bootstrap.default-users.enabled:true}")
    private boolean enabled;

    @Value("${app.bootstrap.admin.email:admin@lexone.local}")
    private String adminEmail;

    @Value("${app.bootstrap.admin.password:Admin123}")
    private String adminPassword;

    @Value("${app.bootstrap.admin.name:Administrador Lexone}")
    private String adminName;

    @Value("${app.bootstrap.dono.email:dono@lexone.local}")
    private String donoEmail;

    @Value("${app.bootstrap.dono.password:Dono1234}")
    private String donoPassword;

    @Value("${app.bootstrap.dono.name:Dono Lexone}")
    private String donoName;

    @Value("${app.bootstrap.dono.phone:(11) 99999-9999}")
    private String donoPhone;

    @Value("${app.bootstrap.escritorio.name:Lexone Advocacia}")
    private String escritorioName;

    @Value("${app.bootstrap.escritorio.cnpj:00.000.000/0001-00}")
    private String escritorioCnpj;

    @Value("${app.bootstrap.escritorio.phone:(11) 99999-9999}")
    private String escritorioPhone;

    @Value("${app.bootstrap.escritorio.email:contato@lexone.local}")
    private String escritorioEmail;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!enabled) {
            return;
        }

        UsuarioModel admin = garantirUsuario(adminEmail, adminName, adminPassword, Role.ADMIN);
        if (adminRepository.findByUsuario_Id(admin.getId()).isEmpty()) {
            AdminModel adminModel = new AdminModel();
            adminModel.setUsuario(admin);
            adminRepository.save(adminModel);
            log.info("Usuario admin padrao criado: {}", adminEmail);
        }

        EscritorioModel escritorio = garantirEscritorio();
        UsuarioModel dono = garantirUsuario(donoEmail, donoName, donoPassword, Role.DONO);
        if (donoRepository.findByUsuario_Id(dono.getId()).isEmpty()) {
            DonoModel donoModel = new DonoModel();
            donoModel.setUsuario(dono);
            donoModel.setEscritorio(escritorio);
            donoModel.setTelefone(donoPhone);
            donoRepository.save(donoModel);
            log.info("Usuario dono padrao criado: {}", donoEmail);
        }
    }

    private UsuarioModel garantirUsuario(String email, String nome, String senha, Role role) {
        return usuarioRepository.findUsuarioByEmail(email)
                .map(usuario -> garantirPerfilBase(usuario, nome, senha, role))
                .orElseGet(() -> {
                    UsuarioModel usuario = new UsuarioModel();
                    usuario.setEmail(email);
                    usuario.setNome(nome);
                    usuario.setSenhaHash(passwordEncoder.encode(senha));
                    usuario.setRole(role);
                    usuario.setAtivo(true);
                    return usuarioRepository.save(usuario);
                });
    }

    private UsuarioModel garantirPerfilBase(UsuarioModel usuario, String nome, String senha, Role role) {
        boolean changed = false;

        if (usuario.getNome() == null || usuario.getNome().isBlank()) {
            usuario.setNome(nome);
            changed = true;
        }

        if (usuario.getSenhaHash() == null || usuario.getSenhaHash().isBlank()) {
            usuario.setSenhaHash(passwordEncoder.encode(senha));
            changed = true;
        }

        if (usuario.getRole() != role) {
            usuario.setRole(role);
            changed = true;
        }

        if (!Boolean.TRUE.equals(usuario.getAtivo())) {
            usuario.setAtivo(true);
            changed = true;
        }

        return changed ? usuarioRepository.save(usuario) : usuario;
    }

    private EscritorioModel garantirEscritorio() {
        return escritorioRepository.findByCnpj(escritorioCnpj)
                .orElseGet(() -> {
                    EscritorioModel escritorio = new EscritorioModel();
                    escritorio.setNomeEscritorio(escritorioName);
                    escritorio.setNomeDono(donoName);
                    escritorio.setCnpj(escritorioCnpj);
                    escritorio.setTelefone(escritorioPhone);
                    escritorio.setEmailContato(escritorioEmail);
                    escritorio.setNumeroAdvogados(0L);
                    return escritorioRepository.save(escritorio);
                });
    }
}
