package com.b9lounge.service;

import com.b9lounge.entity.Notification;
import com.b9lounge.repository.NotificationRepository;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

/**
 * Creates in-app notifications and pushes them to connected clients over STOMP.
 * Topics:
 *   /topic/notifications            (all staff)
 *   /topic/notifications/{role}     (role-targeted)
 *   /topic/kitchen                  (kitchen display)
 *   /topic/bar                      (bar display)
 *   /topic/tables                   (floor plan live status)
 *   /topic/session/{sessionRef}     (customer order tracking)
 */
@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final SimpMessagingTemplate messagingTemplate;

    public NotificationService(NotificationRepository notificationRepository,
                               SimpMessagingTemplate messagingTemplate) {
        this.notificationRepository = notificationRepository;
        this.messagingTemplate = messagingTemplate;
    }

    public Notification notify(String type, String title, String message, String severity,
                               String targetRole, Long targetUserId, String referenceType, Long referenceId) {
        Notification n = new Notification();
        n.setNotificationType(type);
        n.setTitle(title);
        n.setMessage(message);
        n.setSeverity(severity == null ? "INFO" : severity);
        n.setTargetRole(targetRole);
        n.setTargetUserId(targetUserId);
        n.setReferenceType(referenceType);
        n.setReferenceId(referenceId);
        n.setIsRead(false);
        n = notificationRepository.save(n);
        try {
            messagingTemplate.convertAndSend("/topic/notifications", n);
            if (targetRole != null) {
                messagingTemplate.convertAndSend("/topic/notifications/" + targetRole, n);
            }
            if (targetUserId != null) {
                messagingTemplate.convertAndSend("/topic/notifications/user/" + targetUserId, n);
            }
        } catch (Exception ignored) {
            // Realtime push is best effort; the notification row is still persisted.
        }
        return n;
    }

    public void broadcast(String topic, Object payload) {
        try {
            messagingTemplate.convertAndSend(topic, payload);
        } catch (Exception ignored) {
        }
    }
}
