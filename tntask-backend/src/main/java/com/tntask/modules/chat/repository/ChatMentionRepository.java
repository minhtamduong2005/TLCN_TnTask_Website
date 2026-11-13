package com.tntask.modules.chat.repository;


import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import com.tntask.modules.chat.entity.ChatMention;
import com.tntask.modules.chat.entity.ChatMentionId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Collection;
import java.util.UUID;

@Repository
public interface ChatMentionRepository extends JpaRepository<ChatMention, ChatMentionId> {

    List<ChatMention> findByChatMessageId(UUID chatMessageId);

    /** #34: mention (kèm user) của nhiều tin nhắn. */
    @Query("SELECT m FROM ChatMention m JOIN FETCH m.user WHERE m.chatMessage.id IN :messageIds")
    List<ChatMention> findByChatMessageIdInWithUser(@Param("messageIds") Collection<UUID> messageIds);

    void deleteByChatMessageId(UUID chatMessageId);
}
