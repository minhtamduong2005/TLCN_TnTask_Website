package com.tntask.modules.chat.repository;


import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import com.tntask.modules.chat.entity.FileAttachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Collection;
import java.util.UUID;

@Repository
public interface FileAttachmentRepository extends JpaRepository<FileAttachment, UUID> {

    List<FileAttachment> findByChatMessageId(UUID chatMessageId);

    /** #34: tệp đính kèm của nhiều tin nhắn. */
    @Query("SELECT f FROM FileAttachment f WHERE f.chatMessage.id IN :messageIds")
    List<FileAttachment> findByChatMessageIdIn(@Param("messageIds") Collection<UUID> messageIds);

    List<FileAttachment> findByTaskId(UUID taskId);

    Optional<FileAttachment> findFirstByFileUrl(String fileUrl);
}
