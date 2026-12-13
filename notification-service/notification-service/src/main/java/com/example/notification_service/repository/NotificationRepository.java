package com.example.notification_service.repository;

import com.example.notification_service.model.NotificationLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import javax.management.Notification;
import java.util.Optional;

@Repository
public interface NotificationRepository extends JpaRepository<NotificationLog, Long> {
    Optional<Notification> findByOrderId(Long id);
}