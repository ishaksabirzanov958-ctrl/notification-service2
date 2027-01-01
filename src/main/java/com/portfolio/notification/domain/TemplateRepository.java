package com.portfolio.notification.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TemplateRepository extends JpaRepository<MessageTemplate, Long> {
    Optional<MessageTemplate> findFirstByCodeAndChannelOrderByRevisionDesc(String code, Channel channel);
}
