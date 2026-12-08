package com.thecodereveal.shopease.services;

import com.thecodereveal.shopease.entities.EmailNotificationOutbox;
import com.thecodereveal.shopease.repositories.EmailNotificationOutboxRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Calendar;
import java.util.Date;
import java.util.UUID;

@Service
public class EmailNotificationStateService {
    private final EmailNotificationOutboxRepository repository;

    public EmailNotificationStateService(EmailNotificationOutboxRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public EmailNotificationOutbox claim(UUID id) {
        EmailNotificationOutbox notice = repository.findByIdForUpdate(id).orElse(null);
        Date now = new Date();
        if (notice == null || "SENT".equals(notice.getStatus()) ||
                "FAILED".equals(notice.getStatus()) || notice.getNextAttemptAt().after(now)) return null;
        notice.setStatus("SENDING");
        notice.setAttempts(notice.getAttempts() + 1);
        Calendar timeout = Calendar.getInstance();
        timeout.setTime(now);
        timeout.add(Calendar.MINUTE, 5);
        notice.setNextAttemptAt(timeout.getTime());
        return repository.save(notice);
    }

    @Transactional
    public void markSent(UUID id) {
        repository.findByIdForUpdate(id).ifPresent(notice -> {
            notice.setStatus("SENT");
            notice.setSentAt(new Date());
            notice.setLastError(null);
            repository.save(notice);
        });
    }

    @Transactional
    public void markRetry(UUID id, String errorType) {
        repository.findByIdForUpdate(id).ifPresent(notice -> {
            notice.setLastError("Email delivery failed (" + errorType + ")");
            notice.setStatus(notice.getAttempts() >= 10 ? "FAILED" : "PENDING");
            long delayMinutes = Math.min(360, 1L << Math.min(8, notice.getAttempts()));
            Calendar retry = Calendar.getInstance();
            retry.add(Calendar.MINUTE, (int) delayMinutes);
            notice.setNextAttemptAt(retry.getTime());
            repository.save(notice);
        });
    }
}
