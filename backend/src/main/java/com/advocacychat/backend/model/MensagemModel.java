package com.advocacychat.backend.model;

import com.advocacychat.backend.enums.TipoMensagem;
import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.util.ArrayList;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "mensagens")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MensagemModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "chat_id")
    @JsonBackReference
    private ChatModel chat;

    @ManyToOne
    @JoinColumn(name = "usuario_id")
    private UsuarioModel usuario;

    @Enumerated(EnumType.STRING)
    private TipoMensagem tipo;

    @Column(columnDefinition = "TEXT")
    private String conteudo;

    @Column(name = "analise_anexos", columnDefinition = "TEXT")
    private String analiseAnexos;

    @OneToMany(mappedBy = "mensagem", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<MensagemAnexoModel> anexos = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "data_craicao", updatable = false)
    LocalDateTime dataCriacao;
}
