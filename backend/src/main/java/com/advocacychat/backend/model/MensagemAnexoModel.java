package com.advocacychat.backend.model;

import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "mensagem_anexos",
        indexes = {
                @Index(name = "idx_mensagem_anexos_mensagem", columnList = "mensagem_id"),
                @Index(name = "idx_mensagem_anexos_object_key", columnList = "object_key", unique = true)
        }
)
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MensagemAnexoModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "mensagem_id", nullable = false)
    @JsonBackReference
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private MensagemModel mensagem;

    @Column(name = "nome_original", nullable = false)
    private String nomeOriginal;

    @Column(name = "object_key", nullable = false, unique = true, length = 700)
    private String objectKey;

    @Column(name = "mime_type", nullable = false, length = 120)
    private String mimeType;

    @Column(nullable = false)
    private Long tamanho;

    @CreationTimestamp
    @Column(name = "data_envio", updatable = false)
    private LocalDateTime dataEnvio;
}
