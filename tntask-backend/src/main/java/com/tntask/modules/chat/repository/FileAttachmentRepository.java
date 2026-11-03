package com.tntask.modules.chat.repository;

import com.tntask.modules.chat.entity.FileAttachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface FileAttachmentRepository extends JpaRepository<FileAttachment, UUID> {

    List<FileAttachment> findByChatMessageId(UUID chatMessageId);

    List<FileAttachment> findByTaskId(UUID taskId);

    Optional<FileAttachment> findFirstByFileUrl(String fileUrl);
}
