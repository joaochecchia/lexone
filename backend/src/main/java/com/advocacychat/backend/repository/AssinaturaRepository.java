package com.advocacychat.backend.repository;

import com.advocacychat.backend.model.AssinaturaModel;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssinaturaRepository extends JpaRepository<AssinaturaModel, Long> {
    java.util.Optional<AssinaturaModel> findByPagarmeSubscription(String pagarmeSubscription);
}
