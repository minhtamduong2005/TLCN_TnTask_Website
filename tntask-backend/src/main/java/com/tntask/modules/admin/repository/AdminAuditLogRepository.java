package com.tntask.modules.admin.repository;

import com.tntask.modules.admin.entity.AdminAuditAction;
import com.tntask.modules.admin.entity.AdminAuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface AdminAuditLogRepository extends JpaRepository<AdminAuditLog, UUID> {

    Page<AdminAuditLog> findAllByOrderByCreatedAtDesc(Pageable pageable);

    Page<AdminAuditLog> findByActionOrderByCreatedAtDesc(AdminAuditAction action, Pageable pageable);
}
