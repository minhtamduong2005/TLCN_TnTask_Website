package com.tntask.modules.chat.repository;

import com.tntask.modules.chat.entity.ChatMention;
import com.tntask.modules.chat.entity.ChatMentionId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ChatMentionRepository extends JpaRepository<ChatMention, ChatMentionId> {

    List<ChatMention> findByChatMessageId(UUID chatMessageId);

    void deleteByChatMessageId(UUID chatMessageId);
}
