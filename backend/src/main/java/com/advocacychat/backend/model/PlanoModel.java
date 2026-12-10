package com.advocacychat.backend.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "planos_pagarme")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class PlanoModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nome;           // "Básico", "Premium", "Empresarial"
    private String ciclo;          // "mensal", "anual"
    private String pagarmePlanId;
    private Integer valorCentavos;
}
