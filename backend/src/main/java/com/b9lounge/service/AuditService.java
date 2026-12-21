package com.b9lounge.service;

import com.b9lounge.entity.AuditLog;
import com.b9lounge.repository.AuditLogRepository;
import com.b9lounge.security.AuthUser;
import com.b9lounge.security.CurrentUser;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Async
    public void log(String action, String entityType, String entityId, String oldValue, String newValue) {
        AuditLog log = new AuditLog();
        AuthUser user = CurrentUser.getOrNull();
        if (user != null) {
            log.setUserId(user.getId());
            log.setUsername(user.getUsername());
        }
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        log.setOldValue(oldValue);
        log.setNewValue(newValue);
        auditLogRepository.save(log);
    }

    public void logNow(String action, String entityType, String entityId, String newValue) {
        AuditLog log = new AuditLog();
        AuthUser user = CurrentUser.getOrNull();
        if (user != null) {
            log.setUserId(user.getId());
            log.setUsername(user.getUsername());
        }
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        log.setNewValue(newValue);
        auditLogRepository.save(log);
    }
}
